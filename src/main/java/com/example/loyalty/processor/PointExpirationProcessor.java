package com.example.loyalty.processor;

import com.example.loyalty.dto.PointExpirationItem;
import com.example.loyalty.entity.PointLot;
import com.example.loyalty.service.PointExpirationService;
import org.springframework.batch.item.ItemProcessor;
import org.springframework.stereotype.Component;

@Component
public class PointExpirationProcessor implements ItemProcessor<PointLot, PointExpirationItem> {

    private final PointExpirationService pointExpirationService;

    public PointExpirationProcessor(PointExpirationService pointExpirationService) {
        this.pointExpirationService = pointExpirationService;
    }

    @Override
    public PointExpirationItem process(PointLot item) {
        return pointExpirationService.prepareExpiration(item);
    }
}
