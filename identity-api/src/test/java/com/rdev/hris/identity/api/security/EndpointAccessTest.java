package com.rdev.hris.identity.api.security;

import com.rdev.hris.identity.contracts.access.PublicEndpoint;
import com.rdev.hris.identity.contracts.access.RequiresPermission;
import org.junit.jupiter.api.Test;
import org.springframework.web.method.HandlerMethod;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** These mistakes must stop the application from starting. */
class EndpointAccessTest {

    static class Endpoints {
        public void forgotten() { }

        @PublicEndpoint
        @RequiresPermission("identity.users.view")
        public void contradictory() { }

        @RequiresPermission("identity.users.veiw")
        public void misspelled() { }

        @RequiresPermission("identity.users.view")
        public void correct() { }
    }

    @Test
    void onlyCorrectDeclarationsAreAccepted() throws Exception {
        for (String name : new String[]{"forgotten", "contradictory", "misspelled"}) {
            HandlerMethod method = new HandlerMethod(new Endpoints(), name);
            assertThrows(IllegalStateException.class,
                    () -> EndpointAccess.verify(method, Set.of("identity.users.view")), name);
        }
        EndpointAccess.verify(new HandlerMethod(new Endpoints(), "correct"), Set.of("identity.users.view"));
    }
}
