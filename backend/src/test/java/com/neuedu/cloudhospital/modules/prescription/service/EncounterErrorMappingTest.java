package com.neuedu.cloudhospital.modules.prescription.service;

import com.neuedu.cloudhospital.shared.api.EncounterApi;
import com.neuedu.cloudhospital.shared.dto.CurrentUserDTO;
import com.neuedu.cloudhospital.shared.enums.Role;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EncounterErrorMappingTest {
    @TempDir Path temp;
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }

    private RuntimeException encounterFailure(int status, int code) throws Exception {
        Path source=temp.resolve("com/neuedu/cloudhospital/modules/triage/service/EncounterService.java");
        Files.createDirectories(source.getParent());
        Files.writeString(source, """
            package com.neuedu.cloudhospital.modules.triage.service;
            public class EncounterService {
                public static class Failure extends RuntimeException {
                    public final int status, code;
                    public Failure(int status, int code, String message) {
                        super(message); this.status=status; this.code=code;
                    }
                }
            }
            """);
        assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null,null,null,"-d",temp.toString(),source.toString()));
        try (var loader=new URLClassLoader(new java.net.URL[]{temp.toUri().toURL()},null)) {
            var type=loader.loadClass("com.neuedu.cloudhospital.modules.triage.service.EncounterService$Failure");
            return (RuntimeException)type.getConstructor(int.class,int.class,String.class).newInstance(status,code,"test failure");
        }
    }

    private RxAccess access(EncounterApi api) {
        var beans=new StaticListableBeanFactory();
        beans.addBean("visits",api);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                new CurrentUserDTO(1L,Role.DOCTOR,null,201L),null,List.of()));
        return new RxAccess(beans.getBeanProvider(EncounterApi.class),null,null,null);
    }

    @Test void preservesKnownErrorsFromReadAndWrite() throws Exception {
        var api=mock(EncounterApi.class);
        var access=access(api);
        for (int[] pair : new int[][]{{403,20003},{404,10004},{409,10009}}) {
            var failure=encounterFailure(pair[0],pair[1]);
            when(api.getEncounter(4L)).thenThrow(failure);
            assertEquals(pair[0],assertThrows(RxFailure.class,()->access.read(4L)).status);
            when(api.withWriteLock(eq(4L),any())).thenThrow(failure);
            assertEquals(pair[0],assertThrows(RxFailure.class,()->access.locked(4L,()->null)).status);
            reset(api);
        }
    }

    @Test void leavesUnknownErrorsUntouched() throws Exception {
        var api=mock(EncounterApi.class);
        var access=access(api);
        var unknown=encounterFailure(503,60003);
        when(api.getEncounter(4L)).thenThrow(unknown);
        assertSame(unknown,assertThrows(RuntimeException.class,()->access.read(4L)));
        reset(api);
        var unexpected=new IllegalStateException("unexpected");
        when(api.getEncounter(4L)).thenThrow(unexpected);
        assertSame(unexpected,assertThrows(IllegalStateException.class,()->access.read(4L)));
    }
}

