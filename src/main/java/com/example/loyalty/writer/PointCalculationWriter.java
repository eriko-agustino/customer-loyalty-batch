package com.example.loyalty.writer;

import com.example.loyalty.dto.PointCalculationItem;
import com.example.loyalty.service.PointCalculationService;
import org.springframework.batch.item.Chunk;
import org.springframework.batch.item.ItemWriter;
import org.springframework.stereotype.Component;

@Component
public class PointCalculationWriter implements ItemWriter<PointCalculationItem> {

    private final PointCalculationService pointCalculationService;

    public PointCalculationWriter(PointCalculationService pointCalculationService) {
        this.pointCalculationService = pointCalculationService;
    }

    @Override
    public void write(Chunk<? extends PointCalculationItem> chunk) {
        for (PointCalculationItem item : chunk) {
            pointCalculationService.applyPointCalculation(item);
        }
    }
}
