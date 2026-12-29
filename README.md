# MarketingRabbit v2 : des services qui font de vraies actions

Projet RabbitMQ pour le service **Marketing** de la marketplace, dans le style de vos TP
(Java simple, `amqp-client`, packages `ConfigPackage` / `ClientPackage` / `ServerPackage`).

Différence avec la v1 : ici, **chaque service fait un vrai travail** et ne se contente pas d'afficher le message reçu.
Les services gardent leurs données dans le dossier `output/` (points de fidélité, usage des codes promo...).

## Ce que fait chaque service

| Service | Écoute (file) | Action réelle | Messages qu'il publie |
|---|---|---|---|
| **NotificationService** | notificationQueue, customerNotificationQueue | envoie des emails (affichés + écrits dans `output/notifications.log`) : annonce de campagne à tous les clients, points gagnés, récompense, code accepté ou refusé, alerte à l'équipe Marketing | aucun |
| **ProductCatalogService** | catalogQueue | baisse le prix des produits d'une campagne (-20%), puis remet les prix normaux à la fin | aucun |
| **AnalyticsService** | analyticsQueue | compte campagnes, codes épuisés, commandes livrées et chiffre d'affaires (`output/analytics.properties`) | aucun |
| **PromoUsageService** | promoUsageQueue | **vérifie** le code (existe, pas expiré, une fois par client, limite d'utilisations), enregistre l'usage, libère le code si la commande est annulée | PROMO_APPLIED, PROMO_REJECTED, PROMO_CODE_EXHAUSTED |
| **LoyaltyService** | loyaltyQueue | **ajoute des points** (1 point par 10 DT, x2 pour les VIP) ; à 100 points : coupon de 10% ; à 250 points : produit gratuit (les points sont déduits) | POINTS_ADDED, REWARD_EARNED |
| **PromoEngineService** | rawOrdersQueue | calcule la remise selon le montant (0 / 5 / 10 / 15%) + 5% pour un client VIP | commande enrichie |
| **DiscountAppliedService** | discountAppliedQueue | affiche la facture et l'enregistre dans `output/invoices.csv` | aucun |

Les services se parlent entre eux : par exemple `LoyaltyService` publie `REWARD_EARNED`, et `NotificationService` envoie l'email au client.

## Le flux

```
CampaignManagementSystem --CAMPAIGN_STARTED/ENDED--> [campaignEventsExchange : FANOUT]
                                                        |--> NotificationService (emails à tous les clients)
                                                        |--> ProductCatalogService (prix -20% puis retour normal)
                                                        '--> AnalyticsService

OrderSystem --ORDER_WITH_PROMO / ORDER_CANCELLED--> [orderEventsExchange : DIRECT] --> PromoUsageService
            --ORDER_COMPLETED-----------------------------------------------------> LoyaltyService
                                                                               '--> AnalyticsService (même clé, 2e file)

PromoUsageService --PROMO_APPLIED / PROMO_REJECTED--\
LoyaltyService    --POINTS_ADDED / REWARD_EARNED-----+--> [customerEventsExchange : DIRECT] --> NotificationService
PromoUsageService --PROMO_CODE_EXHAUSTED--> [campaignEventsExchange] (alerte Marketing)

OrderPromoRequestClient --> [rawOrdersExchange : HEADERS, hasPromo=true] --> PromoEngineService
      --> [enrichedOrdersExchange : HEADERS, discountLevel] --> DiscountAppliedService (facture)
```

## Lancer le projet

1. `docker compose up -d` (RabbitMQ ; interface sur http://localhost:15672, guest / guest)
2. Lancer **une fois** `ConfigPackage.BrokerConfigs`
3. Lancer les 7 services de `ServerPackage` (chacun dans sa fenêtre Run, ils restent actifs)
4. Lancer les producteurs, un par un, en regardant les consoles des services

## Résultats attendus

**CampaignManagementSystem** (campagne Black Friday -20% sur les produits 1 et 2)
- 5 emails envoyés (un par client), prix du casque 120 -> 96 DT et du clavier 80 -> 64 DT
- après Entrée : email à l'équipe Marketing, prix remis à la normale

**OrderSystem** (WELCOME10 : -10%, 2 utilisations maximum, une fois par client ; BLACK20 : expiré)

| Commande | Ce qui se passe |
|---|---|
| 101 (Ferdawes, WELCOME10) | code accepté (1/2), remise 12.00 DT, email au client |
| 102 (Ferdawes, WELCOME10) | refusée : "vous avez déjà utilisé ce code" |
| 103 (Faten, WELCOME10) | acceptée (2/2) + alerte "code épuisé" à l'équipe Marketing |
| 104 (Malek, WELCOME10) | refusée : "limite d'utilisation atteinte" |
| 105 (Sami, BLACK20) | refusée : "code expiré" |
| 103 annulée | le code est libéré (1/2) |
| 101 livrée (108 DT) | +10 points pour Ferdawes |
| 106 livrée (650 DT, VIP) | +130 points, coupon de 10% (code FID10-U3-1), il reste 30 points |
| 107 livrée (1400 DT, VIP) | +280 points, produit gratuit (code FREE-U4-1), il reste 30 points |

**OrderPromoRequestClient** (factures dans `output/invoices.csv`)

| Commande | Total | Remise | À payer |
|---|---|---|---|
| O001 | 40 | aucune (pas de facture de remise) | - |
| O002 (regular) | 120 | 5% = 6.00 | 114.00 |
| O003 (VIP) | 250 | 10% + 5% VIP = 15% = 37.50 | 212.50 |
| O004 (VIP) | 520 | 15% + 5% VIP = 20% = 104.00 | 416.00 |
| O005 | 90 | sans code promo : ignorée | - |

## Recommencer à zéro

Arrêtez les services et supprimez le dossier `output/`. Sinon, relancer `OrderSystem` ne refera pas gagner de points :
une commande déjà traitée est ignorée (c'est voulu, pour éviter de compter deux fois le même message).

## Ce qui reste simplifié (par rapport à un vrai projet)

- Les messages sont du texte `cle=valeur;cle=valeur` (en vrai : JSON).
- Les données sont dans de petits fichiers (en vrai : une base de données par service).
- Les emails sont simulés (en vrai : un serveur SMTP).
- Les messages sont acquittés automatiquement (`autoAck = true`) : si un service plante pendant le traitement, le message est perdu.
  En vrai, on acquitte à la main (`basicAck`) après le traitement.
- Le service Commande valide normalement le code promo **avant** le paiement avec un appel REST (voir la version Spring Boot).
  Ici, tout passe par RabbitMQ pour mieux voir le fonctionnement des messages.

## Dépannage

Si les accents s'affichent mal dans la console IntelliJ, ajoutez l'option de lancement `-Dstdout.encoding=UTF-8`.
