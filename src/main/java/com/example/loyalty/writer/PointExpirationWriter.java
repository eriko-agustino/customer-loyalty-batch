package com.example.loyalty.writer;

import com.example.loyalty.dto.PointExpirationItem;
import com.example.loyalty.service.PointExpirationService;
import org.springframework.batch.item.Chunk;
import org.springframework.batch.item.ItemWriter;
import org.springframework.stereotype.Component;

@Component
public class PointExpirationWriter implements ItemWriter<PointExpirationItem> {

    private final PointExpirationService pointExpirationService;

    public PointExpirationWriter(PointExpirationService pointExpirationService) {
        this.pointExpirationService = pointExpirationService;
    }

    @Override
    public void write(Chunk<? extends PointExpirationItem> chunk) {
        for (PointExpirationItem item : chunk) {
            pointExpirationService.expireLot(item);
        }
    }
}
