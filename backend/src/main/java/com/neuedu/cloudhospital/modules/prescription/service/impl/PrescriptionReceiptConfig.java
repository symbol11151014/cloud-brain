package com.neuedu.cloudhospital.modules.prescription.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.neuedu.cloudhospital.modules.prescription.service.ReceiptPort;
import com.neuedu.cloudhospital.modules.prescription.service.RxFailure;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Optional;
import java.util.function.Supplier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Configuration
@Profile({"mysql", "prod"})
public class PrescriptionReceiptConfig {
    @Bean
    @ConditionalOnMissingBean(ReceiptPort.class)
    ReceiptPort prescriptionReceipts(JdbcTemplate sql, ObjectMapper json) {
        return new DatabaseReceipt(sql, json);
    }

    static class DatabaseReceipt implements ReceiptPort {
        private final JdbcTemplate sql;
        private final ObjectMapper json;
        DatabaseReceipt(JdbcTemplate sql, ObjectMapper json) { this.sql=sql; this.json=json; }
        private record Receipt(String hash, String response) {}

        private String hash(Object value) {
            try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(json.writeValueAsBytes(value))); }
            catch (Exception e) { throw new IllegalStateException("Cannot prepare receipt",e); }
        }
        private void validate(String operation, String key) {
            if (operation==null || operation.isBlank() || operation.length()>64 || key==null || key.isBlank() || key.length()>128)
                throw new RxFailure(400,"幂等键或操作无效");
        }
        private <T> Optional<T> read(long user,String op,String key,Object request,Class<T> type,boolean lock) {
            var rows=sql.query("SELECT request_hash, response_json FROM rx_idempotency WHERE user_id=? AND operation=? AND key_hash=?"+(lock?" FOR UPDATE":""),
                    (rs,n)->new Receipt(rs.getString(1),rs.getString(2)),user,op,hash(key));
            if (rows.isEmpty()) return Optional.empty();
            var row=rows.get(0);
            if (!row.hash().equals(hash(request))) throw new RxFailure(409,"幂等键已用于不同请求");
            if (row.response()==null) throw new RxFailure(409,"请求正在处理，请稍后重试");
            try { return Optional.of(json.readValue(row.response(),type)); }
            catch (Exception e) { throw new IllegalStateException("Cannot read receipt",e); }
        }
        public <T> Optional<T> replay(long user,String op,String key,Object request,Class<T> type) {
            validate(op,key);
            return read(user,op,key,request,type,false);
        }
        @Transactional(propagation=Propagation.MANDATORY)
        public <T> T once(long user,String op,String key,Object request,Class<T> type,Supplier<T> write) {
            validate(op,key);
            String keyHash=hash(key), requestHash=hash(request);
            int inserted=sql.update("INSERT IGNORE INTO rx_idempotency(user_id,operation,key_hash,request_hash) VALUES(?,?,?,?)",user,op,keyHash,requestHash);
            if (inserted==0) return read(user,op,key,request,type,true).orElseThrow();
            T result=write.get();
            try {
                sql.update("UPDATE rx_idempotency SET response_json=? WHERE user_id=? AND operation=? AND key_hash=?",json.writeValueAsString(result),user,op,keyHash);
            } catch (Exception e) { throw new IllegalStateException("Cannot store receipt",e); }
            return result;
        }
    }
}
