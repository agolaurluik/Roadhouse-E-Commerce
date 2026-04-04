package com.roadhousestrings.ecommerce_app.shared.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@DisplayName("TokenHasher")
class TokenHasherTest {

	@Test
	@DisplayName("hashToken returns deterministic SHA-256 value")
	void hashTokenDeterministic() {
		String token = "guest-token-123";

		String hash1 = TokenHasher.hashToken(token);
		String hash2 = TokenHasher.hashToken(token);

		assertThat(hash1).isEqualTo(hash2);
		assertThat(hash1).startsWith("sha256:");
		assertThat(TokenHasher.isDeterministicHash(hash1)).isTrue();
	}

	@Test
	@DisplayName("verifyToken validates deterministic SHA-256 hash")
	void verifyDeterministicHash() {
		String token = "guest-token-abc";
		String hash = TokenHasher.hashToken(token);

		assertThat(TokenHasher.verifyToken(token, hash)).isTrue();
		assertThat(TokenHasher.verifyToken("another-token", hash)).isFalse();
	}

	@Test
	@DisplayName("verifyToken supports legacy BCrypt hashes")
	void verifyLegacyBcryptHash() {
		String token = "legacy-guest-token";
		String bcryptHash = new BCryptPasswordEncoder(10).encode(token);

		assertThat(TokenHasher.isLegacyBcryptHash(bcryptHash)).isTrue();
		assertThat(TokenHasher.verifyToken(token, bcryptHash)).isTrue();
		assertThat(TokenHasher.verifyToken("wrong-token", bcryptHash)).isFalse();
	}
}