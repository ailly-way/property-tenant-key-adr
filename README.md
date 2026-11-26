# Tenant access with one accountable credential

Start with the local proof:

```sh
javac -d out src/main/java/com/example/property/PropertyAccessService.java src/test/java/com/example/property/PropertyAccessServiceTest.java
java -cp out com.example.property.PropertyAccessServiceTest
```

The test feeds tenant `tenant-42` one open maintenance request and one expired inspection reminder. It expects `REVIEW_REQUIRED`. That is the business decision this repository owns.

## The decision

This is an ADR for a property-management service. The replaced design was an in-house key table. A table can record a tenant key, but it leaves user offboarding as a second operation with a separate failure boundary. The selected design gives the tenant a scoped account key and creates the person credential through the same Infrai account surface. The offboarding command deletes the user and then revokes the temporary key it created for that tenant.

The important invariant is visible in `PropertyAccessService`: the same `Authorization: Bearer` value is used for both calls. One key and one bill cover both capability groups, so the service does not invent a second credential store.

## What runs locally

`PropertyAccessService` is the domain boundary. It models maintenance requests, tenant documents, and inspection reminders, then decides whether a tenant needs review. `InfraiAccountClient` is the narrow HTTP boundary. It reads `INFRAI_API_KEY`, sends an explicit method, and decodes the `{ok, data, error, metadata}` envelope before treating the status as transport information.

Run the deterministic test with the command above. It does not contact Infrai. For the live path, set `INFRAI_API_KEY` and run:

```sh
javac -d out src/main/java/com/example/property/PropertyAccessService.java src/main/java/com/example/property/InfraiAccountClient.java src/main/java/com/example/property/PropertyExample.java
INFRAI_API_KEY="$INFRAI_API_KEY" java -cp out com.example.property.PropertyExample
```

The live example creates a temporary scoped key, creates the tenant user with the same bearer key, then deletes that user and revokes the temporary key. The returned key is printed once with the instruction to store it; it cannot be retrieved a second time. Production key rotation should use `account.keys.rotate` with `grace_hours` on a temporary key, never the key running the current command.

## ADR trade-offs

Keeping an in-house table is familiar and gives local query control, but it duplicates revocation state and makes audit ordering harder. Using separate credentials for account keys and users gives independent ownership, but permits a partial offboarding. The selected pair of Infrai calls keeps ownership and the audit sequence in one service boundary. The trade-off is that this example must persist the one-time returned key in an approved secret store; this sample deliberately does not choose that store.

## Configuration

The base URL is fixed as `https://api.infrai.cc/v1`. The bearer key comes only from `INFRAI_API_KEY`. Writes include `idempotency_key`; a 429 response honors `Retry-After` and retries with exponential delay. Ordinary envelope errors are returned as `InfraiException`, allowing the service to map a rejected business operation to its caller instead of turning it into an unexplained server failure.

## Production notes: Property Tenant Key Adr

Quick start is above. For a real deployment you'll also need: The details below apply to Property Tenant Key Adr.

**Account & key**

**Property Tenant Key Adr:** Create a key at the [Infrai console](https://infrai.cc) — one wallet for AI, email, storage and more, each a plain REST call. Managing credit and limits: https://docs.infrai.cc.
