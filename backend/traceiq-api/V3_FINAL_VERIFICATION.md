# TraceIQ V3 final verification

## December 19, 2026 FoodDeliveryDemo follow-up

The final isolated regression suite passed 97 tests with zero failures, errors or skips. Actual HTTP and JVM evidence from a separate FoodDeliveryDemo instance verified the generalized guard and rejection handling:

| Report | Scenario and evidence | Result |
| --- | --- | --- |
| #175 | Incorrect delivery request, HTTP 400, API only | Identified the missing courier field, rejection at line 71 and permitted value; runtime branch remains unconfirmed. |
| #176 | Wrong customer, HTTP 500, API only | Ranked line 84 first and identified line 87 as an alternative branch. |
| #177 | Wrong customer, HTTP 500 and JVM trace | Matched line 84 and explained the recipient-address mismatch. |
| #178 | Wrong address, HTTP 500, API only | Ranked line 84 first while listing line 87; exact branch remained unknown. |
| #187 | Wrong address, HTTP 500 and JVM trace | Matched line 87 and explained the address comparison. |
| #188 | Missing note, HTTP 500 and JVM trace | Matched line 75 and identified the null accessor. |
| #189 | Insufficient portions, HTTP 409 and framework log | Reported the explicit rejection reason, without claiming a source defect. |
| #190 | Successful delivery, HTTP 200 | Reported no established failure. |
| #191 | Duplicate delivery, HTTP 409 and framework log | Reported that the order was already delivered and withheld a defect claim. |

All reports retained `NOT_VALIDATED`. No FoodDeliveryDemo code was patched. HTTP-only ranking remains a hypothesis, and handled rejections need an expected business contract to establish whether a software defect exists.

## December 19, 2026 V3 maintenance verification

- Final isolated Maven verification passed 92 tests with zero failures, errors or skips, including the original V1 and V2 tests. The dashboard JavaScript passed syntax checking.
- The redesigned workspace and shared approved catalog build on the earlier browser and two-account checks. The catalog regression checks that only the operator manages shared projects and that repository paths are rechecked before analysis.
- Live FoodDeliveryDemo checkout evidence reproduced HTTP 400. Report #167 identified the mismatched delivery request record, including absent `courierId`, `address`, and `note`, and extra `dishId` and `quantity`. These field differences are observations; requiredness and the precise rejection remain contract-dependent. The earlier replay #166 exposed invalid JSON caused by redaction. The corrected V3 preserves JSON structure while masking sensitive values.
- Synthetic HTTP 401 control #168 completed with authentication guidance. Report #158 remained accessible to its owner. The new reports retained `NOT_VALIDATED`.
- PostgreSQL, the recovered Kafka topic, Ollama, V3 and the banking demo passed local readiness checks. ShopEase and FoodDeliveryDemo catalog endpoints returned HTTP 200. The local startup configuration was backed up and updated to the verified recovery store; original database and Kafka directories were preserved.


The [December 16 ShopEase verification](V3_SHOPEASE_VERIFICATION.md) extends the independent-repository checks below. It documents the V3-only runtime evidence rules, the disposable PostgreSQL regression, and the isolated Kafka dead-letter exercise.

## Exception reasoning follow-up

The previous orders arithmetic reports already contained the JVM message `/ by zero` and valid `PricingService.split` frames. The processor only had a dedicated path for a documented null fallback. Other exceptions went through selection of a generic source candidate whose missing-evidence text always requested a trace. API-only ranking scored chained calls but had no score for a known integer zero divisor.

The live regression used the existing banking and orders services and a disposable dispatch Spring Boot app on port 8088. Its HTTP captures and original JVM exception lines are local test artifacts under `target/v3-live`. Each failure was submitted with API details alone, real JVM logs alone, and both together. Confidence is about the supplied evidence and indexed source. The actual deployed source version remains unknown without a matching identifier.

| HTTP evidence | API-only result | Logs / combined result |
| --- | --- | --- |
| POST `/dispatch/allocate` with `{"number":0}`, HTTP 500 | #78 ranked integer remainder and followed zero through `allocation` to `remainder`, LOW. | #79/#80, `ArithmeticException`, `remainder`, line 9. Divisor `slots` was zero, HIGH. |
| POST `/dispatch/scan` with `{"number":3}`, HTTP 500 | #81 ranked the preceding array construction and suggested the wrong exception family. | #82/#83, `ArrayIndexOutOfBoundsException`, `scan`, line 13, MEDIUM. |
| POST `/dispatch/lane` with `{"number":4}`, HTTP 500 | #84 found the source statement but incorrectly suggested null handling. | #85/#86, `IndexOutOfBoundsException`, `lane`, line 16, MEDIUM. |
| POST `/dispatch/parse` with `{"text":"ten"}`, HTTP 500 | #87 abstained. | #88/#89, `NumberFormatException`, `parse`, line 19, MEDIUM. |
| POST `/dispatch/load` with `{"text":"absent"}`, HTTP 500 | #90 ranked the right call but incorrectly suggested null handling. | #91/#92 lacked the `java.util` exception line because the initial test capture filtered it out. Corrected captures #108/#109 identified `NoSuchElementException`, `load`, line 22, and explained the empty value, MEDIUM. |
| POST `/dispatch/weigh` with `{"text":"parcel"}`, HTTP 500 | #93 ranked `weigh`, line 25 as a possible site, LOW. | #94/#95, `ClassCastException`, `weigh`, line 25, MEDIUM. Runtime message identifies incompatible types. |
| POST `/dispatch/label` with `{}`, HTTP 500 | #96 abstained. | #97/#98, `NullPointerException`, `label`, line 28, MEDIUM. The report preserved the JVM message and indexed dereference. |
| POST `/dispatch/zone` with `{"text":"west"}`, HTTP 500 | #99 ranked the guard as a possible site, LOW. | #100/#101, `IllegalArgumentException`, `zone`, line 32, HIGH. The mapped statement explicitly rejects the argument. |
| POST `/dispatch/unsupported` with `{}`, HTTP 500 | #102 ranked the explicit throw as a possible site, LOW. | #103/#104, unsupported `IllegalStateException`, line 37, LOW. The generic fallback preserved the mapped source and message. |

None of the dispatch cases had enough business evidence for an automatic code suggestion. The arithmetic results gave conditional guidance about rejecting or defining behavior for zero. No arithmetic patch was authored for testing because TraceIQ returned none.

Initial replays #72–77 preserved the banking behavior and corrected the arithmetic ranking and cause. Exact saved suggestion #74 was copied into an isolated banking build. Its `SYNTH-01` request changed from HTTP 500 to 200 with `STANDARD`. Normal tier, negative amount, and missing account checks passed. Zero still returned 200. This external result is separate from the saved `NOT_VALIDATED` label.

The first control pass exposed a generic null hypothesis for a handled 400 and for a successful 200. That led to the explicit no-failure or insufficient-client-error paths. API-only calls without an indexed literal null proof now use a neutral source-site description.

| Original report | Final replay | Final result |
| --- | --- | --- |
| #59, #62 | #120, #121 | LOW-confidence possible null dereference at `AccountService.paymentTier`, line 17. No incorrect validation conclusion or automatic patch. |
| #63 | #116 | HIGH-confidence null receiver from the supplied JVM trace and mapped line, with the same documented fallback. |
| #68 | #117 | LOW-confidence integer division candidate at `PricingService.split`, line 13. The indexed call path supplies `units = 0`. Exact runtime cause remains open. |
| #69, #70 | #119, #118 | HIGH-confidence `ArithmeticException`, line 13. The division failed because `units` was zero. The reports did not request another trace and supplied conditional, contract-dependent guidance. |
| #81, #84, #90 | #110, #111, #112 | Neutral possible source sites. The first remains off by one source statement. None identifies the runtime exception type from a generic 500. |
| #105, #106, #107 | #122, #123, #113 | The handled 400 yielded insufficient evidence to infer its cause. Both successful HTTP 200 controls produced no failure hypothesis or patch. |
| #108, #109 | #115, #114 | Confirmed empty-value diagnosis from the complete JVM exception line and mapped frame. |

Changed in this follow-up: `ExceptionAnalysis.java`, `InvestigationProcessor.java`, `ExceptionAnalysisTest.java`, `V3_IMPLEMENTATION.md`, `V3_TEST_REPORT.md`, `V3_LEARNING_GUIDE.md` and this report. The dispatch fixture and raw HTTP captures are under `target/v3-live/exception-fixture`. Replay summaries are in `target/v3-live/exception-final-summary.json` and the isolated banking result is in `target/v3-live/exception-bank-fix.json`.

Report 124 rechecked the explicit argument rejection on the final package. The full final-source `mvn -o test` run passed 83 tests with zero failures, errors or skips, including V1, V2 and V3. The final #116 suggestion matched the independently tested #74 patch exactly. Readiness checks passed for TraceIQ and its dependencies, and the original orders app returned HTTP 200 for the normal quote.

## Banking proposal from report 63

Retrieved the exact Java method body from report 63 and applied it only in a disposable banking copy. Both the original and patched builds packaged successfully with Maven and ran separately on loopback port 8085. The table compares actual HTTP response values. JSON key order varied in the error bodies, so the final comparison checked their fields by name.

| `POST /api/payments` input | Baseline | Patched copy | Outcome |
| --- | --- | --- | --- |
| `SYNTH-01`, 1000 | 500 `Internal Server Error` | 200, `acceptedCents: 1000`, `tier: STANDARD` | Passed |
| `SYNTH-02`, 1000 | 200, `acceptedCents: 1000`, `tier: STANDARD` | Same | Passed |
| `SYNTH-02`, -1 | 400 `INVALID_AMOUNT`, `Payment amount must be strictly positive` | Same | Passed |
| `SYNTH-MISSING`, 1000 | 400 `ACCOUNT_NOT_FOUND`, `The synthetic account does not exist` | Same | Passed |
| `SYNTH-02`, 0 | 200, `acceptedCents: 0`, `tier: STANDARD` | Same | Existing boundary defect recorded separately |

## Independent orders project

The new Spring Boot fixture has its own controllers, DTOs, order and pricing services, repository, validation policy and business exception handler. I connected it through the actual dashboard as **Synthetic orders** without a TraceIQ restart. The dashboard showed 12 files, 12 classes and 12 methods. The investigation requests used observed HTTP payloads, responses and application logs. Expected answers were kept in the verification checks.

### Manual reproduction

1. Start the fixture from the repository root with `mvn -f orders-demo/pom.xml spring-boot:run`. It listens at `127.0.0.1:8086`. Reuse it if it is already running.
2. In the [V3 dashboard](http://127.0.0.1:8083/investigations.html), select **Synthetic orders** or connect `C:\Projects\TraceIQ\backend\traceiq-api\orders-demo` with read-only access.
3. Send a local `POST` request with `Content-Type: application/json` to a path in the table. For example, `Invoke-WebRequest http://127.0.0.1:8086/api/orders/reservations -Method Post -ContentType application/json -Body '{"sku":"SKU-GIFT","units":2}'` reproduces the HTTP 500.
4. Submit the observed response and request in **API failure** mode. For a 500, compare a second report using only the real stack trace from the orders application console. For combined evidence, keep **API failure** selected and paste the stack trace into its logs field.

| Route | Payload | Observed HTTP result |
| --- | --- | --- |
| `/api/orders/reservations` | `{"sku":"SKU-GIFT","units":2}` | 500, Spring `Internal Server Error` |
| `/api/orders/reservations` | `{"sku":"SKU-TEA","units":0}` | 200, `shippingLabel: AMBIENT`, `centsPerUnit: 0`, `units: 0` |
| `/api/orders/quotes` | `{"sku":"SKU-TEA","units":0}` | 500, Spring `Internal Server Error` |
| `/api/orders/quotes` | `{"sku":"SKU-TEA","units":2}` | 200, `shippingLabel: AMBIENT`, `centsPerUnit: 300`, `units: 2` |
| `/api/orders/reservations` | `{"sku":"SKU-TEA","units":-1}` | 400 `INVALID_QUANTITY`, `Quantity must be strictly positive` |
| `/api/orders/reservations` | `{"sku":"SKU-MISSING","units":2}` | 400 `UNKNOWN_SKU`, `The product is unavailable` |

### Investigation accuracy

The ground truth was checked against the fixture source and the JVM logs. The reports were submitted to the live V3 API after connecting the project in the browser. I also opened the saved reports in the dashboard.

| Report | Input evidence | Actual investigation | Verdict |
| --- | --- | --- | --- |
| 64 | Gift reservation, API only | `ShippingService.label`, line 12, 13 edges. The literal `ProductRepository` lookup supplies a null `shippingLabel`. LOW confidence, runtime cause explicitly open, no patch. | Passed as a source hypothesis |
| 65, 66 | Gift reservation, logs only and combined | `NullPointerException`, `ShippingService.label`, line 12, 13 edges. The JVM and source both identify the null return from `product.shippingLabel()`. HIGH confidence, `GENERAL` guard suggested, deployed version unknown. | Passed |
| 67 | Zero reservation, API only | `QuantityPolicy.check`, line 7, 13 edges. It evaluated `units < 0` as false for zero and explained why the positive-quantity contract was violated. Suggested `units <= 0`. HIGH confidence in the source contract mismatch. | Passed |
| 68 | Zero quote, API only | 18 edges. It ranked `ShippingService.label`, line 12, and suggested a possible null dereference at LOW confidence. It asked for runtime details and offered no patch. The live failure was integer division by zero at `PricingService.split`, line 13. | Failed top diagnosis, uncertainty preserved |
| 69, 70 | Zero quote, logs only and combined | `ArithmeticException`, `PricingService.split`, line 13, 18 edges. The mapped expression was `cents / units`, reached via controller → order service → pricing service → `split`. The reports stayed at LOW confidence and asked for a stack trace already supplied. They omitted the cause `/ by zero` from the explanation and gave no patch. The dashboard displayed `SOURCE_VERSION_UNKNOWN`. | Partial. Exception and source passed, causal explanation failed. |
| 71 | Negative reservation, API only | `QuantityPolicy.check`, line 7, 13 edges. `units = -1` makes `units < 0` true and agrees with the 400 response. MEDIUM confidence, expected rejection, no patch. | Passed |

### Isolated orders fix results

The exact proposals were applied in separate copies and both packaged with Maven. Each was run on port 8087 and checked with six HTTP requests. Both original fixture source trees matched their pre-test hashes.

| Proposal | Failing or invalid input after patch | Normal and unrelated behavior |
| --- | --- | --- |
| 65 and 66, identical shipping guard | Gift reservation changed from 500 to 200 with `shippingLabel: GENERAL`. | Normal tea quote stayed 200 at 300 cents per unit. Negative quantity and missing SKU stayed 400. Zero reservation stayed 200 and zero quote stayed 500. |
| 67, quantity boundary | Zero reservation changed from 200 to 400 `INVALID_QUANTITY`. Zero quote changed from 500 to the same 400 because it was rejected before pricing. | Normal quote, negative quantity and missing SKU kept their prior responses. The gift reservation still returned 500 in this separate copy. |
| 68–70, arithmetic | No arithmetic-specific proposal was returned, so there was no patch to compile or validate. | The boundary guard prevents this zero-quantity HTTP path. The division method itself retains its zero-divisor behavior. |

Raw verification outputs are under `target/v3-live` in `final-bank-results.json`, `orders-http.json`, `orders-result-*.json`, `orders-fix-results.json` and `final-followup-maven.log`. The reports show a limitation in ranking arithmetic expressions from API-only evidence and turning an explicit arithmetic exception message into a source-grounded explanation. Source version identity still requires build evidence.

## Regression and scope

- `mvn -o test` passed all 81 tests with zero failures, errors or skips against the separate test database. This includes V1, V2 and V3, with tests for contradictory model output and unsupported confidence. No `clean` was run in the active checkout.
- Authenticated access to report 63 succeeded. The outside directory request returned 403. A separate synthetic user received 404 when indexing the orders project and when fetching report 63.
- `traceiq-local.ps1` now captures native stdout and stderr separately and checks the Kafka CLI exit code. Windows PowerShell accepted the existing topic and rejected a nonexistent topic.
- This verification adds `orders-demo/pom.xml`, its 12 Java files and application properties, updates `traceiq-local.ps1`, and adds this report and the demo guide reference. Earlier V3 grounding and local startup changes remain in the working tree.

External verification runs an exact saved suggestion in a disposable application copy and records the outcome here. TraceIQ's persisted `NOT_VALIDATED` status describes its built-in pipeline and stays as recorded.
