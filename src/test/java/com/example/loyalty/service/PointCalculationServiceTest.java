package com.example.loyalty.service;

import com.example.loyalty.repository.CustomerRepository;
import com.example.loyalty.repository.PointLotRepository;
import com.example.loyalty.repository.PointTransactionRepository;
import com.example.loyalty.repository.PurchaseTransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ExtendWith(MockitoExtension.class)
class PointCalculationServiceTest {

    @Mock
    private CustomerRepository customerRepository;
    @Mock
    private PurchaseTransactionRepository purchaseTransactionRepository;
    @Mock
    private PointLotRepository pointLotRepository;
    @Mock
    private PointTransactionRepository pointTransactionRepository;

    private PointCalculationService service;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(Instant.parse("2026-01-15T10:00:00Z"), ZoneOffset.UTC);
        service = new PointCalculationService(
                customerRepository,
                purchaseTransactionRepository,
                pointLotRepository,
                pointTransactionRepository,
                fixedClock
        );
    }

    @Test
    void calculatePoints_1250Yen_earns12Points() {
        assertThat(service.calculatePoints(new BigDecimal("1250.00"))).isEqualTo(12L);
    }

    @Test
    void calculatePoints_1999Yen_earns19Points() {
        assertThat(service.calculatePoints(new BigDecimal("1999.00"))).isEqualTo(19L);
    }

    @Test
    void calculatePoints_99Yen_earns0Points() {
        assertThat(service.calculatePoints(new BigDecimal("99.00"))).isEqualTo(0L);
    }

    @Test
    void calculatePoints_100Yen_earns1Point() {
        assertThat(service.calculatePoints(new BigDecimal("100.00"))).isEqualTo(1L);
    }

    @Test
    void calculatePoints_negativeOrNull_throwsException() {
        assertThatThrownBy(() -> service.calculatePoints(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.calculatePoints(new BigDecimal("-1.00")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
