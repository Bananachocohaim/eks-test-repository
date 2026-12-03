package com.example.ekstest;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@CrossOrigin(origins = "*")
public class HelloController {

	@GetMapping("/api/hello")
	public HelloResponse hello() {
		Thread current = Thread.currentThread();
		return new HelloResponse(
				"Hello from Spring Boot on EKS test app!",
				Runtime.version().toString(),
				current.isVirtual(),
				current.toString(),
				Instant.now().toString()
		);
	}

	public record HelloResponse(
			String message,
			String javaVersion,
			boolean virtualThread,
			String threadInfo,
			String serverTime
	) {
	}
}
