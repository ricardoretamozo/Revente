package com.revente.backend.application.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

/** Housekeeping that runs every minute: expirations and payouts after events. */
@Component
@RequiredArgsConstructor
public class MarketplaceJobs {

    private final OrderService orderService;
    private final OfferService offerService;

    @Scheduled(fixedDelayString = "${app.marketplace.jobs-delay-ms:60000}")
    public void run() {
        orderService.expireReservations();
        offerService.expireOffers();
        orderService.releaseAfterEvents();
    }
}
