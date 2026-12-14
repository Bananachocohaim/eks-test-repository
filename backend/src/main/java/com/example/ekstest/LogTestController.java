package com.example.ekstest;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@CrossOrigin(origins = "*")
public class LogTestController {

	private static final Logger log = LoggerFactory.getLogger(LogTestController.class);

	private final ObservationRegistry observationRegistry;

	public LogTestController(ObservationRegistry observationRegistry) {
		this.observationRegistry = observationRegistry;
	}

	@GetMapping("/api/log-test")
	public LogTestResponse logTest() {
		log.info("log-test endpoint called");

		String innerResult = Observation.createNotStarted("log-test.inner-work", observationRegistry)
				.observe(() -> {
					log.debug("doing inner work");
					simulateWork();
					log.warn("inner work took longer than expected (simulated warning)");
					return "inner-work-done";
				});

		try {
			simulateFailure();
		} catch (RuntimeException e) {
			log.error("simulated failure while processing log-test request", e);
		}

		log.info("log-test endpoint finished, innerResult={}", innerResult);

		return new LogTestResponse("log-test completed, check Loki/Tempo", Instant.now().toString());
	}

	private void simulateWork() {
		try {
			Thread.sleep(50);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	private void simulateFailure() {
		throw new IllegalStateException("intentional test exception for log-test endpoint");
	}

	public record LogTestResponse(String message, String serverTime) {
	}
}
