package com.example.ekstest;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class HelloControllerTest {

	@Autowired
	private TestRestTemplate restTemplate;

	@Test
	void helloReturnsExpectedFields() {
		HelloController.HelloResponse response = restTemplate.getForObject(
				"/api/hello", HelloController.HelloResponse.class);

		assertThat(response.message()).isNotBlank();
		assertThat(response.virtualThread()).isFalse();
	}
}
