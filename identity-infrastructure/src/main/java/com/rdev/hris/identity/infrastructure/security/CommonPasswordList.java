package com.rdev.hris.identity.infrastructure.security;

import com.rdev.hris.identity.domain.user.CommonPasswords;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.stream.Collectors;

@Component
class CommonPasswordList implements CommonPasswords {

    private final Set<String> passwords;

    CommonPasswordList() throws IOException {
        passwords = new ClassPathResource("identity/common-passwords.txt").getContentAsString(StandardCharsets.UTF_8)
                .lines().filter(line -> !line.isBlank() && !line.startsWith("#")).collect(Collectors.toSet());
    }

    @Override
    public boolean contains(String lowerCasePassword) {
        return passwords.contains(lowerCasePassword);
    }
}
