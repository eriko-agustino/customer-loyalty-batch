package com.example.loyalty.exception;

public class InsufficientPointsException extends RuntimeException {

    public InsufficientPointsException(long requestedPoints, long availablePoints) {
        super("Insufficient points: requested " + requestedPoints + ", available " + availablePoints);
    }
}
