# MarketingRabbit

A small RabbitMQ project for the **Marketing service** of the marketplace, written in the same style as the
TP projects (WelcomeRabbit, HospitalCenterRabbit, LaboratoireMedical): plain Java, `amqp-client`,
packages `ConfigPackage` / `ClientPackage` / `ServerPackage`, one `main` per class.

It reuses exactly the three exchange types seen in the TPs:

| Part | Exchange type | Idea (taken from) | Marketing scenario |
|------|---------------|-------------------|--------------------|
| A | **Fanout** | patientEventsExchange (Hospital) | Marketing announces campaign events to everybody |
| B | **Direct** | medicalRequestsExchange (Hospital) | Order service sends targeted events to Marketing |
| C | **Headers** | rawResultsExchange -> enrichedResultsExchange (Laboratoire) | Raw order -> discount level computed -> filtered delivery |

## Map

```
PART A (fanout)
CampaignManagementSystem --> [campaignEventsExchange] --> notificationQueue --> NotificationService
                                                      --> catalogQueue      --> ProductCatalogService
                                                      --> analyticsQueue    --> AnalyticsService

PART B (direct)
OrderSystem --> [orderEventsExchange] --ORDER_WITH_PROMO--> promoUsageQueue --> PromoUsageService
                                      --ORDER_CANCELLED---> promoUsageQueue
                                      --ORDER_COMPLETED---> loyaltyQueue    --> LoyaltyService

PART C (headers)
OrderPromoRequestClient --> [rawOrdersExchange] --hasPromo=true--> rawOrdersQueue --> PromoEngineService
                                                                                          |  adds header discountLevel
                                                                                          v
   DiscountAppliedService <-- discountAppliedQueue <-- [enrichedOrdersExchange] (levels standard / high / premium)
```

## Run it (same order as in the TPs)

1. Start RabbitMQ: `docker compose up -d` (web UI: http://localhost:15672, guest / guest)
2. Run `ConfigPackage.BrokerConfigs` once. It creates every exchange, queue and binding.
3. Start the consumers you want to watch (each one stays running in its own Run window):
   `NotificationService`, `ProductCatalogService`, `AnalyticsService`, `PromoUsageService`,
   `LoyaltyService`, `PromoEngineService`, `DiscountAppliedService`
4. Run a producer:
   - `CampaignManagementSystem`: the 4 events appear in the 3 fanout consumers (each receives all 4)
   - `OrderSystem`: ORDER_WITH_PROMO and ORDER_CANCELLED go to `PromoUsageService`, ORDER_COMPLETED goes to `LoyaltyService`
   - `OrderPromoRequestClient`: see below

## What to observe in part C

| Order | Total | hasPromo | discountLevel | Result |
|-------|-------|----------|---------------|--------|
| O001 | 40 | true | none (0%) | reaches PromoEngineService, **not** delivered to DiscountAppliedService |
| O002 | 120 | true | standard (5%) | delivered |
| O003 | 250 | true | high (10%) | delivered |
| O004 | 520 | true | premium (15%) | delivered |
| O005 | 90 | false | - | stopped at the raw exchange (no binding matches) |

## Things to try (to really understand)

- Stop `LoyaltyService`, run `OrderSystem`, then check the `loyaltyQueue` in the web UI: the message waits in the queue.
  Start `LoyaltyService` and it receives it.
- In `OrderSystem`, change a routing key to something unknown (e.g. `ORDER_REFUNDED`): the message is dropped, because no binding matches.
- In `BrokerConfigs`, add `"none"` to `allowedLevels`, run it, then run `OrderPromoRequestClient` again: O001 now reaches the end.

## From these TPs to the real marketplace

- The Order service publishes `ORDER_WITH_PROMO` on `orderEventsExchange`; Marketing consumes it in `PromoUsageService` (count the usage of a promo code).
- Marketing publishes campaign events on `campaignEventsExchange`; the Notification service, the Product catalog and the analytics each have their own queue.
- If your classmates use other exchange names or routing keys, only `BrokerConfigs` and the strings in the clients need to change.
