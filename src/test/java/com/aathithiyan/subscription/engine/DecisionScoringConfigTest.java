package com.aathithiyan.subscription.engine;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DecisionScoringConfigTest {

    @Test
    void getInstanceReturnsSameInstance() {
        DecisionScoringConfig first = DecisionScoringConfig.getInstance();
        DecisionScoringConfig second = DecisionScoringConfig.getInstance();

        assertThat(first).isNotNull().isSameAs(second);
    }

    @Test
    void getInstanceIsThreadSafeUnderConcurrentAccess() throws InterruptedException {
        int threads = 16;
        Set<DecisionScoringConfig> instances = ConcurrentHashMap.newKeySet();
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threads);

        try (ExecutorService executor = Executors.newFixedThreadPool(threads)) {
            for (int i = 0; i < threads; i++) {
                executor.submit(() -> {
                    try {
                        startLatch.await();
                        instances.add(DecisionScoringConfig.getInstance());
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    } finally {
                        doneLatch.countDown();
                    }
                });
            }
            startLatch.countDown();
            assertThat(doneLatch.await(5, TimeUnit.SECONDS)).isTrue();
        }

        assertThat(instances).hasSize(1);
    }

    @Test
    void reflectionCannotCreateSecondInstance() throws NoSuchMethodException {
        DecisionScoringConfig existing = DecisionScoringConfig.getInstance();
        assertThat(existing).isNotNull();

        Constructor<DecisionScoringConfig> constructor = DecisionScoringConfig.class.getDeclaredConstructor();
        constructor.setAccessible(true);

        assertThatThrownBy(constructor::newInstance)
                .isInstanceOf(InvocationTargetException.class)
                .hasCauseInstanceOf(IllegalStateException.class);
    }

    @Test
    void resolveTierMatchesConfiguredThresholds() {
        DecisionScoringConfig config = DecisionScoringConfig.getInstance();

        assertThat(config.resolveTier(60.0)).isEqualTo(OptimizationTier.HIGH);
        assertThat(config.resolveTier(35.0)).isEqualTo(OptimizationTier.MEDIUM);
        assertThat(config.resolveTier(34.9)).isEqualTo(OptimizationTier.LOW);
    }
}
