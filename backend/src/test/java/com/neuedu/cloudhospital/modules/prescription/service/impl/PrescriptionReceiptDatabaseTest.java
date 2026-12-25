package com.neuedu.cloudhospital.modules.prescription.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.neuedu.cloudhospital.modules.prescription.service.RxFailure;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.List;
import com.neuedu.cloudhospital.shared.dto.ClinicalInfoDTO;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="RX_RECEIPT_IT", matches="true")
@EnabledIfEnvironmentVariable(named="DB_URL", matches="jdbc:mysql://127[.]0[.]0[.]1:[0-9]+/cloud_joint_rx_test_[0-9]+([?].*)?")
class PrescriptionReceiptDatabaseTest {
    @Test void replayAndConflictAreScopedAndTransactional() {
        var source=new DriverManagerDataSource(System.getenv("DB_URL"),System.getenv("DB_USERNAME"),System.getenv("DB_PASSWORD"));
        var sql=new JdbcTemplate(source);
        var receipt=new PrescriptionReceiptConfig.DatabaseReceipt(sql,new ObjectMapper());
        var transaction=new TransactionTemplate(new DataSourceTransactionManager(source));
        var calls=new AtomicInteger();
        transaction.executeWithoutResult(status -> {
            assertEquals("saved",receipt.once(999991,"testOperation","test-key","request",String.class,()->{ calls.incrementAndGet(); return "saved"; }));
            assertEquals("saved",receipt.once(999991,"testOperation","test-key","request",String.class,()->{ calls.incrementAndGet(); return "wrong"; }));
            assertEquals(1,calls.get());
            assertEquals(409,assertThrows(RxFailure.class,()->receipt.once(999991,"testOperation","test-key","changed",String.class,()->"wrong")).status);
            assertEquals("other",receipt.once(999992,"testOperation","test-key","changed",String.class,()->"other"));
            status.setRollbackOnly();
        });
        assertEquals(0,sql.queryForObject("SELECT COUNT(*) FROM rx_idempotency WHERE user_id IN (999991,999992)",Integer.class));
    }

    @Test void concurrentRetriesOnlyWriteOnce() throws Exception {
        var source=new DriverManagerDataSource(System.getenv("DB_URL"),System.getenv("DB_USERNAME"),System.getenv("DB_PASSWORD"));
        var sql=new JdbcTemplate(source);
        var receipt=new PrescriptionReceiptConfig.DatabaseReceipt(sql,new ObjectMapper());
        var transaction=new TransactionTemplate(new DataSourceTransactionManager(source));
        var calls=new AtomicInteger();
        var start=new CountDownLatch(1);
        var executor=Executors.newFixedThreadPool(2);
        long user=999993L;
        try {
            java.util.concurrent.Callable<String> request=()->{
                start.await();
                return transaction.execute(status->receipt.once(user,"concurrencyTest","same-key","same-request",String.class,()->{
                    calls.incrementAndGet();
                    try { Thread.sleep(100); } catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IllegalStateException(e); }
                    return "saved";
                }));
            };
            var first=executor.submit(request);
            var second=executor.submit(request);
            start.countDown();
            assertEquals("saved",first.get(10,TimeUnit.SECONDS));
            assertEquals("saved",second.get(10,TimeUnit.SECONDS));
            assertEquals(1,calls.get());
        } finally {
            executor.shutdownNow();
            sql.update("DELETE FROM rx_idempotency WHERE user_id=? AND operation=?",user,"concurrencyTest");
        }
    }

    @Test void aiDraftReceiptRejectsChangedClinicalInformationOrDrugs() {
        var source=new DriverManagerDataSource(System.getenv("DB_URL"),System.getenv("DB_USERNAME"),System.getenv("DB_PASSWORD"));
        var sql=new JdbcTemplate(source);
        var receipt=new PrescriptionReceiptConfig.DatabaseReceipt(sql,new ObjectMapper());
        var transaction=new TransactionTemplate(new DataSourceTransactionManager(source));
        var clinical=new ClinicalInfoDTO(601L,"模拟主诉","模拟病史",null,"模拟检查",null);
        var input=new RxAssistant.CaseInput(clinical,123L,List.of(1L));
        var alteredClinical=new RxAssistant.CaseInput(new ClinicalInfoDTO(601L,"不同主诉","模拟病史",null,"模拟检查",null),123L,List.of(1L));
        var alteredDrugs=new RxAssistant.CaseInput(clinical,123L,List.of(2L));
        transaction.executeWithoutResult(status -> {
            assertEquals("draft",receipt.once(999994,"draftPrescription","same-key",input,String.class,()->"draft"));
            assertEquals("draft",receipt.replay(999994,"draftPrescription","same-key",input,String.class).orElseThrow());
            assertEquals(409,assertThrows(RxFailure.class,()->receipt.replay(999994,"draftPrescription","same-key",alteredClinical,String.class)).status);
            assertEquals(409,assertThrows(RxFailure.class,()->receipt.replay(999994,"draftPrescription","same-key",alteredDrugs,String.class)).status);
            var recompose=List.of(44L,1,input);
            assertEquals("revision",receipt.once(999994,"recomposePrescription","redo-key",recompose,String.class,()->"revision"));
            assertEquals("revision",receipt.replay(999994,"recomposePrescription","redo-key",recompose,String.class).orElseThrow());
            assertEquals(409,assertThrows(RxFailure.class,()->receipt.replay(999994,"recomposePrescription","redo-key",List.of(44L,1,alteredDrugs),String.class)).status);
            status.setRollbackOnly();
        });
    }
}
