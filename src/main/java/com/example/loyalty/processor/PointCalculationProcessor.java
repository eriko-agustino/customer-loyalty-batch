package com.example.loyalty.processor;

import com.example.loyalty.dto.PointCalculationItem;
import com.example.loyalty.entity.PurchaseTransaction;
import com.example.loyalty.service.PointCalculationService;
import org.springframework.batch.item.ItemProcessor;
import org.springframework.stereotype.Component;

@Component
public class PointCalculationProcessor implements ItemProcessor<PurchaseTransaction, PointCalculationItem> {

    private final PointCalculationService pointCalculationService;

    public PointCalculationProcessor(PointCalculationService pointCalculationService) {
        this.pointCalculationService = pointCalculationService;
    }

    @Override
    public PointCalculationItem process(PurchaseTransaction item) {
        return pointCalculationService.preparePointCalculation(item);
    }
}
