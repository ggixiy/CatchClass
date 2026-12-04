package com.catchclass.auth.internal.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

/** Модульні тести генерації та хешування токенів оновлення сесії. */
class TokenHasherTest {

    @Test
    void generatedTokensAreUniqueAndUrlSafe() {
        Set<String> tokens = new HashSet<>();
        for (int i = 0; i < 100; i++) {
            tokens.add(TokenHasher.generateRawToken());
        }
        assertThat(tokens).hasSize(100);
        assertThat(tokens).allSatisfy(t -> assertThat(t).hasSize(43).matches("[A-Za-z0-9_-]+"));
    }

    @Test
    void hashIsDeterministicSha256InHex() {
        String hash = TokenHasher.hash("token");
        assertThat(hash).isEqualTo(TokenHasher.hash("token")).hasSize(64).matches("[0-9a-f]+");
    }

    @Test
    void differentTokensHaveDifferentHashes() {
        assertThat(TokenHasher.hash("token-a")).isNotEqualTo(TokenHasher.hash("token-b"));
    }

    @Test
    void hashDoesNotContainRawToken() {
        String raw = TokenHasher.generateRawToken();
        assertThat(TokenHasher.hash(raw)).doesNotContain(raw);
    }
}
