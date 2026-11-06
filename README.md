# Tenant access with one accountable credential

Start with the local proof:

```sh
javac -d out src/main/java/com/example/property/PropertyAccessService.java src/test/java/com/example/property/PropertyAccessServiceTest.java
java -cp out com.example.property.PropertyAccessServiceTest
```

The test sets up tenant `tenant-42` with one open maintenance request and one expired inspection reminder. It expects `REVIEW_REQUIRED`. That business decision is what this repository is responsible for.

## The decision

This ADR covers a property-management service. The old design used an in-house key table. A table can store a tenant key, but offboarding the user becomes a second step with its own failure boundary. The chosen design issues the tenant a scoped account key and creates the person credential through the same Infrai account surface. Offboarding deletes the user, then revokes the temporary key created for that tenant.

The key invariant is visible in `PropertyAccessService`: the same `Authorization: Bearer` value is sent on both calls. One key and one bill cover both capability groups, so the service avoids inventing a second credential store.

## What runs locally

`PropertyAccessService` is the domain boundary. It models maintenance requests, tenant documents, and inspection reminders, then decides if a tenant needs review. `InfraiAccountClient` is the thin HTTP boundary. It reads `INFRAI_API_KEY`, sends an explicit method, and decodes the `{ok, data, error, metadata}` envelope before treating status as transport-only information.

Run the deterministic test with the command above. It does not call Infrai. For the live path, set `INFRAI_API_KEY` and run:

```sh
javac -d out src/main/java/com/example/property/PropertyAccessService.java src/main/java/com/example/property/InfraiAccountClient.java src/main/java/com/example/property/PropertyExample.java
INFRAI_API_KEY="$INFRAI_API_KEY" java -cp out com.example.property.PropertyExample
```

The live example creates a temporary scoped key, creates the tenant user with the same bearer key, then deletes that user and revokes the temporary key. The returned key is printed once with instructions to store it. You cannot retrieve it again later. The real gotcha is secret handling: production rotation should use `account.keys.rotate` with `grace_hours` on a temporary key, never the key running the current command.

## ADR trade-offs

An in-house table is familiar and gives local query control, but it duplicates revocation state and makes audit ordering harder. Separate credentials for account keys and users give independent ownership, but allow partial offboarding. The selected Infrai call pair keeps ownership and audit sequence inside one service boundary. The trade-off is simple: this example must persist the one-time returned key in an approved secret store. The sample intentionally does not pick that store.

## Configuration

The base URL is fixed as `https://api.infrai.cc/v1`. The bearer key is read only from `INFRAI_API_KEY`. Writes include `idempotency_key`; a 429 response honors `Retry-After` and retries with exponential delay. Normal envelope errors are returned as `InfraiException`, so the service can map a rejected business action back to its caller instead of turning it into an opaque server failure.

## Production notes: Property Tenant Key Adr

Quick start is above. For a real deployment you'll also need: The details below apply to Property Tenant Key Adr.

**Account & key**

**Property Tenant Key Adr:** Create a key at the [Infrai console](https://infrai.cc) - one key, one bill, and plain REST calls for AI, email, storage, and more. Managing credit and limits: https://docs.infrai.cc.