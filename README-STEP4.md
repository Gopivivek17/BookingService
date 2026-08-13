# CruiseLine Microservices — Step 4: booking-service (+ updated voyage-service)

This step adds **booking-service** and updates **voyage-service**. It's the
first time two services talk to each other.

## IMPORTANT: two things to install

1. **Replace** your existing `voyage-service` with the one in this zip — it now
   has new *internal* endpoints (`/api/voyages/internal/**`) that booking calls.
   (Your data is safe; only code changed.)
2. **Add** the new `booking-service`.

Re-import both in STS if needed (File → Import → Existing Maven Projects).

## How booking talks to voyage (the design)

- booking-service does NOT touch voyage's database. It calls voyage-service
  over HTTP using **OpenFeign** (`VoyageClient`), resolving "VOYAGE-SERVICE"
  through Eureka.
- **Reads:** voyage info + a cabin snapshot (price, max occupancy, availability).
- **Writes:** it asks voyage-service to `occupy` / `release` a cabin —
  voyage-service owns that data and does the category-availability cascade.
- The caller's **JWT is forwarded** on these calls, so voyage-service
  authenticates the request as the same user.
- **Notifications** call notification-service, which doesn't exist yet — those
  calls fail silently for now and will start working once we build it.
- `voyageName` and `cabinNumber` are copied onto the booking when it's created,
  so listing/viewing bookings needs no call to voyage-service.

## Run order

discovery (8761) → gateway (8081) → auth (8082) → **voyage (8083)** →
**booking (8084)**

## Verify (end-to-end, through the gateway on 8081)

All requests use Postman with `Authorization: Bearer <token>` from an admin
login, unless noted.

### 1. Set up test data (voyage → category → cabin) as ADMIN
- Create a voyage (if you haven't): `POST /api/voyages` (status `OPEN`). Note
  its `voyageId` (say `1`).
- Create a category: `POST http://localhost:8081/api/voyages/categories`
  ```json
  {
    "voyageId": 1,
    "categoryName": "BALCONY",
    "deck": "Deck 9",
    "beddingConfig": "1 Queen",
    "maxOccupancy": 2,
    "basePrice": 1500.00,
    "totalCabins": 5
  }
  ```
  Note the returned `categoryId` (say `1`).
- Create a cabin: `POST http://localhost:8081/api/voyages/cabins`
  ```json
  { "categoryId": 1, "cabinNumber": "9001", "deck": "Deck 9", "location": "MIDSHIP" }
  ```
  Note the returned `cabinId` (say `1`).

### 2. Create a booking (as ADMIN or a PASSENGER)
`POST http://localhost:8081/api/bookings`
```json
{
  "voyageId": 1,
  "cabinId": 1,
  "paxCount": 2,
  "diningPreference": "Early seating",
  "passengers": [
    { "name": "Jane Traveler", "dateOfBirth": "1990-05-01", "gender": "F", "nationality": "US" },
    { "name": "John Traveler", "dateOfBirth": "1988-03-12", "gender": "M", "nationality": "US" }
  ]
}
```
Expect `201 Created`. The response includes `voyageName` and `cabinNumber`
(proving the denormalized snapshot), and `totalCost` = basePrice × paxCount
(1500 × 2 = 3000).

### 3. Confirm the cross-service effect
- `GET http://localhost:8081/api/voyages/categories/1/cabins` → the cabin's
  `status` is now **OCCUPIED** (booking asked voyage to occupy it).
- `GET http://localhost:8081/api/voyages/1/categories` → the category's
  `availableCabins` dropped by 1.

### 4. Cancel and re-check
- `DELETE http://localhost:8081/api/bookings/{bookingId}` → `200`.
- Re-check the cabin: back to **AVAILABLE**, availability restored. That's
  booking asking voyage to `release` the cabin.

## What this proves for your project

- Inter-service communication via **OpenFeign + Eureka** (no hard-coded URLs)
- **Database-per-service** ownership (booking never touches voyage's tables)
- **JWT propagation** across services
- **Graceful degradation** (notifications don't block bookings)

## Known limitation (good to mention to your professor)

With synchronous calls, if voyage-service is down when booking, the booking
fails cleanly (rolled back). A production system would add a **circuit breaker**
and/or move to **event-driven messaging + the Saga pattern** for stronger
resilience and cross-service consistency. The code is structured so that's a
future enhancement, not a rewrite.

## Ports / identity

- booking-service: port **8084**, registers as **BOOKING-SERVICE**, database
  `cruiseline_booking`.
