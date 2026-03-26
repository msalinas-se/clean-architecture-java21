# Clean Architecture vs Hexagonal Architecture

Same payment domain. Two structural approaches. 100% domain test coverage enforced by JaCoCo.

Built with Java 21 + Spring Boot 3. Both modules are self-contained Spring Boot applications.

---

## The Question This Repo Answers

> *"What's actually different between Clean Architecture and Hexagonal Architecture?"*

Both isolate the domain from infrastructure. Both use dependency inversion. Both result in testable, framework-independent core logic. The differences are **naming conventions, layer granularity, and explicit prescriptions** — not fundamental concepts.

---

## Side-by-Side Comparison

### Layer Naming

| Concept | Clean Architecture (Uncle Bob) | Hexagonal (Ports & Adapters) |
|---|---|---|
| Core business rules | **Entities** (`domain/entity/`) | **Domain Model** (`domain/model/`) |
| Application orchestration | **Use Cases** (`usecase/`) | **Application Services** (`application/service/`) |
| Input contract | **Input Boundary** (`ProcessPaymentUseCase` interface) | **Input Port** (`ProcessPaymentUseCase` interface) |
| Output contract | **Output Boundary / Gateway** (`PaymentGateway`) | **Output Port** (`PaymentRepositoryPort`) |
| HTTP/REST handler | **Controller** (`adapter/controller/`) | **Primary Adapter** (`infrastructure/adapter/input/`) |
| DB/persistence | **Gateway** (`adapter/gateway/`) | **Secondary Adapter** (`infrastructure/adapter/output/`) |
| Framework wiring | **Frameworks layer** (`infrastructure/config/`) | **Infrastructure config** (`infrastructure/config/`) |
| Domain-only logic | **Inline in Interactor** | **Domain Service** (`domain/service/`) |

### File Paths for the Same Thing

```
CLEAN ARCHITECTURE                          HEXAGONAL ARCHITECTURE
──────────────────────────────────────────────────────────────────────────────
domain/entity/Payment.java             ←→  domain/model/Payment.java
domain/entity/Account.java             ←→  domain/model/Account.java
domain/valueobject/Money.java          ←→  domain/valueobject/Money.java

usecase/ProcessPaymentUseCase.java     ←→  application/port/input/ProcessPaymentUseCase.java
usecase/ProcessPaymentInteractor.java  ←→  application/service/ProcessPaymentService.java
usecase/port/output/PaymentGateway.java ←→ application/port/output/PaymentRepositoryPort.java
usecase/port/output/AccountGateway.java ←→ application/port/output/AccountRepositoryPort.java

adapter/controller/PaymentController.java ←→ infrastructure/adapter/input/PaymentRestAdapter.java
adapter/gateway/InMemoryPaymentGateway.java ←→ infrastructure/adapter/output/InMemoryPaymentRepository.java
infrastructure/config/CleanArchConfig.java ←→ infrastructure/config/HexagonalConfig.java
```

### The One Real Difference: Domain Services

Clean Architecture has Interactors that **contain** all application + coordination logic. Hexagonal Architecture (influenced by DDD) encourages extracting reusable logic into explicit **Domain Services**.

```
Clean Architecture:                   Hexagonal Architecture:
ProcessPaymentInteractor {            ProcessPaymentService {
  // Fraud check inline:                // Delegates to Domain Service:
  if (recentPayments.size() >= 3) {    if (fraudService.isFraudulent(recent)) {
    payment.flagAsFraud();               payment.flagAsFraud();
  }                                    }
}                                     }

                                      FraudDetectionDomainService {
                                        isFraudulent(List<Payment>) → boolean
                                      }
```

The Domain Service is independently testable, reusable across use cases, and carries explicit domain language.

### Dependency Rule (identical in both)

```
                        ▲  dependencies point inward only
Clean Architecture:

  [Frameworks] → [Interface Adapters] → [Use Cases] → [Entities]

Hexagonal Architecture:

  [Infrastructure] → [Application Ports] → [Domain]
  [Primary Adapters] ────────────────────►  [Input Ports]
                                         ◄──  [Output Ports] ── [Secondary Adapters]
```

---

## Domain: Payment System

Both modules implement a payment processing domain with complex business rules:

**Payment entity rules:**
- Amount must be > 0
- Source ≠ destination account (no self-transfer)
- Status transitions: `PENDING → COMPLETED | FAILED | FRAUD_SUSPECTED`
- Terminal states cannot be re-transitioned

**Account entity rules:**
- Balance cannot go below zero (no overdraft)
- Daily transfer limit: $10,000 (resets at midnight UTC)
- Daily spent is computed from the account's own payment history — pure domain operation, no repository call

**Use case / application service rules:**
- Both accounts must exist
- Payment currency must match account currency
- Fraud detection: ≥ 3 non-failed outbound payments in the last 60s → `FRAUD_SUSPECTED`, no debit
- On debit failure: payment saved as `FAILED`, exception re-thrown (422 at REST layer)

---

## 100% Domain Test Coverage

JaCoCo enforces `LINE` and `BRANCH` coverage = 1.00 for all `*.domain.*` packages. The build **fails** if coverage drops below 100%.

```bash
mvn verify   # Runs tests + coverage check
```

Coverage report: `target/site/jacoco/index.html`

**Domain tests use no mocks, no Spring, no database.** Just plain Java objects:

```java
// No @SpringBootTest, no @MockBean, no Mockito — pure JUnit 5
@Test
void insufficientBalance() {
    Account account = Account.create("owner", Money.of(100.0, Currency.USD), DAILY_LIMIT);
    assertThatThrownBy(() -> account.debit(Money.of(101.0, Currency.USD)))
        .isInstanceOf(DomainException.class)
        .hasMessageContaining("INSUFFICIENT_BALANCE");
}
```

**Use case / application service tests use in-memory fakes** — not Mockito. Fakes enforce the port contract honestly:

```java
static class FakePaymentGateway implements PaymentGateway, FraudDetectionGateway {
    final Map<String, Payment> store = new ConcurrentHashMap<>();
    // Real storage behavior, not stubbed return values
}
```

### Test Coverage by Layer

| Layer | Clean Architecture | Hexagonal |
|---|---|---|
| Domain (entities / value objects) | 100% line + branch | 100% line + branch |
| Use Case / Application Service | In-memory fakes | In-memory fakes |
| Adapters | Manual testing / integration | Manual testing / integration |

---

## Quick Start

```bash
# Run both modules
cd clean-architecture && mvn spring-boot:run   # :8080
cd hexagonal-architecture && mvn spring-boot:run  # :8081

# Or run tests + coverage
mvn verify
```

**Process a payment (Clean Architecture):**
```bash
curl -s -X POST http://localhost:8080/clean/payments \
  -H "Content-Type: application/json" \
  -d '{"sourceAccountId":"acct-alice","destinationAccountId":"acct-bob","amount":1000,"currency":"USD"}' \
  | python3 -m json.tool
```

**Process a payment (Hexagonal):**
```bash
curl -s -X POST http://localhost:8081/hexagonal/payments \
  -H "Content-Type: application/json" \
  -d '{"sourceAccountId":"acct-alice","destinationAccountId":"acct-bob","amount":1000,"currency":"USD"}' \
  | python3 -m json.tool
```

**Trigger fraud detection (3 rapid requests):**
```bash
for i in 1 2 3 4; do
  curl -s -X POST http://localhost:8080/clean/payments \
    -H "Content-Type: application/json" \
    -d '{"sourceAccountId":"acct-alice","destinationAccountId":"acct-bob","amount":10,"currency":"USD"}' \
    | python3 -m json.tool
done
# 4th payment will be FRAUD_SUSPECTED
```

**Trigger daily limit:**
```bash
curl -s -X POST http://localhost:8080/clean/payments \
  -H "Content-Type: application/json" \
  -d '{"sourceAccountId":"acct-alice","destinationAccountId":"acct-bob","amount":10001,"currency":"USD"}' \
  | python3 -m json.tool
# → 422 DAILY_LIMIT_EXCEEDED
```

---

## Project Structure

```
clean-architecture-java21/
├── pom.xml                                    # Parent — JaCoCo coverage enforcement
│
├── clean-architecture/                        # Uncle Bob's Clean Architecture
│   └── src/main/java/com/demo/clean/
│       ├── domain/
│       │   ├── entity/    Payment.java        # Enterprise Business Rules
│       │   │              Account.java
│       │   ├── valueobject/ Money.java        # Immutable value objects
│       │   │                AccountId.java
│       │   │                PaymentId.java
│       │   └── exception/ DomainException.java
│       ├── usecase/       ProcessPaymentUseCase.java      # Input Boundary
│       │                  ProcessPaymentInteractor.java   # Application rules
│       │   └── port/
│       │       ├── input/  ProcessPaymentCommand.java
│       │       │           PaymentResponse.java
│       │       └── output/ PaymentGateway.java            # Output Boundaries
│       │                   AccountGateway.java
│       │                   FraudDetectionGateway.java
│       ├── adapter/
│       │   ├── controller/ PaymentController.java         # Interface Adapter
│       │   └── gateway/    InMemoryPaymentGateway.java    # Gateway implementations
│       └── infrastructure/
│           └── config/     CleanArchConfig.java           # Spring wiring
│
└── hexagonal-architecture/                    # Ports & Adapters
    └── src/main/java/com/demo/hexagonal/
        ├── domain/
        │   ├── model/      Payment.java       # Domain Model
        │   │               Account.java
        │   ├── valueobject/ Money.java
        │   ├── exception/  DomainException.java
        │   └── service/    FraudDetectionDomainService.java  # Domain Service (DDD)
        ├── application/
        │   ├── port/
        │   │   ├── input/  ProcessPaymentUseCase.java    # Input Port
        │   │   └── output/ PaymentRepositoryPort.java    # Output Ports
        │   │               AccountRepositoryPort.java
        │   └── service/    ProcessPaymentService.java    # Implements Input Port
        └── infrastructure/
            ├── adapter/
            │   ├── input/  PaymentRestAdapter.java       # Primary Adapter
            │   └── output/ InMemoryPaymentRepository.java # Secondary Adapter
            └── config/     HexagonalConfig.java
```

---

## When to Use Each

**Choose Clean Architecture when:**
- You want maximum explicitness about layer responsibilities
- You're following Uncle Bob's writings directly
- Your team uses "Interactor" and "Gateway" language
- You want the Presenter pattern for output formatting

**Choose Hexagonal when:**
- You're combining with DDD (Aggregates, Domain Services, Repositories)
- You prefer "Primary/Secondary Adapter" language
- You want explicit Domain Services for reusable business logic
- Your team is more familiar with the "ports and adapters" metaphor

**In practice:** Most teams mix both. The naming matters less than the outcome — a domain that can be tested without starting a Spring context.
