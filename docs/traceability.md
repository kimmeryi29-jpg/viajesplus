# Matriz de trazabilidad (T018, T023, T028)

Requisito → criterio → prueba automatizada → caso del Plan de pruebas (hoja *Pruebas* del Excel).
Resultado de la ejecución en GitHub Actions (CI #2, commit d6eb085): **93 pruebas, 0 fallos** (17 unitarias + 76 de aceptación). `PostgresMigrationIT` se omitió en CI porque el runner no expuso Docker a Testcontainers; las migraciones V1–V4 se verificaron sobre PostgreSQL en el despliegue de Render.

| Requisito | Criterio | Prueba automatizada | Caso Excel | Resultado |
|---|---|---|---|---|
| REQ-VIA-001 | AC-001.1 | `ReservationApiIT.RequestReservation.validRequestIsPending` | 4 | ✅ |
| REQ-VIA-002 | AC-002.1 | `QuoteCalculatorTest.totalIsPriceTimesTravelers`, `RequestReservation.quote` | 3 | ✅ |
| REQ-VIA-002 | AC-002.2 | `QuoteCalculatorTest.oneTraveler`, `RequestReservation.advisorQuotes` | 3 | ✅ |
| REQ-VIA-002 | AC-002.3 | `QuoteCalculatorTest.zeroTravelersIsInvalid`, `moreThanMaxTravelersIsInvalid` | 5 | ✅ |
| REQ-VIA-003 | AC-003.1 | `RequestReservation.missingDate`, `zeroTravelers` | 5 | ✅ |
| REQ-VIA-004 | AC-004.1 | `Decide.noSeats` | 8 | ✅ |
| REQ-VIA-004 | AC-004.2 | `Decide.exactSeats` | 6 | ✅ |
| REQ-VIA-004 | AC-004.3 | `RequestReservation.pendingHoldsSeats` | 8 | ✅ |
| REQ-VIA-004 | RN-03 (HU-09) | `concurrentConfirmationsForLastSeat` | 8 | ✅ |
| REQ-VIA-005 | AC-005.1 | `AdvancePolicyTest.fourDaysIsNotEnough`, `Decide.fourDays` | 10 | ✅ |
| REQ-VIA-005 | AC-005.2 | `AdvancePolicyTest.fiveDaysIsEnough`, `Decide.fiveDays` | 6 | ✅ |
| REQ-VIA-006 | AC-006.1 | `Decide.noHotel` | 9 | ✅ |
| REQ-VIA-006 | AC-006.2 | `Decide.providerReportsAvailability` | 9 | ✅ |
| REQ-VIA-007 | AC-007.1 | `Decide.confirm`, `Decide.customerIsNotified` | 6 | ✅ |
| REQ-VIA-007 | AC-007.2 | `Decide.inboxOrderedByDeparture` | — | ✅ |
| REQ-VIA-008 | AC-008.1 | `Decide.rejectWithoutReason`, `WebPagesIT.rejectWithoutReasonShowsError` | 7 | ✅ |
| REQ-VIA-008 | AC-008.2 | `Decide.rejectWithReason` | 7 | ✅ |
| REQ-VIA-009 | AC-009.1 | `Assign.hotelOnlyForConfirmed`, `Assign.hotelNeedsConfirmedAvailability` | 11 | ✅ |
| REQ-VIA-009 | AC-009.2 | `Assign.guideClash` | 12 | ✅ |
| REQ-VIA-009 | AC-009.3 | `Assign.driverClash` | 12 | ✅ |
| REQ-VIA-009 | AC-009.4 | `Assign.crewIsNotified` | 11 | ✅ |
| REQ-VIA-010 | AC-010.1 | `Cancel.cancelReleasesSeats`, `Cancel.onlyOwnerCancels` | 13 | ✅ |
| REQ-VIA-010 | AC-010.2 | `RefundPolicyTest.cannotCancelOnDepartureDay`, `Cancel.departureReached` | 13 | ✅ |
| REQ-VIA-011 | AC-011.1 | `auditTrail` | 18 | ✅ |
| REQ-VIA-012 | AC-012.1 | `Access.noCredentials`, `Access.wrongPassword`, `Access.validCredentials` | 1 | ✅ |
| REQ-VIA-012 | AC-012.2 | `Access.clientCannotConfirm`, `onlyOwnReservations`, `WebPagesIT.forbiddenPage` | 2 | ✅ |
| REQ-VIA-013 | AC-013.1 | `RefundPolicyTest.percentByDaysBefore[19,15]`, `Cancel.cancelReleasesSeats` | 14 | ✅ |
| REQ-VIA-013 | AC-013.2 | `RefundPolicyTest.percentByDaysBefore[14,10,7]`, `Cancel.halfRefund` | 15, 16 | ✅ |
| REQ-VIA-013 | AC-013.3 | `RefundPolicyTest.percentByDaysBefore[6]`, `Cancel.noRefund` | 17 | ✅ |
| REQ-VIA-013 | AC-013.4 | `Cancel.accountantSeesRefund` | 13–17 | ✅ |
| REQ-VIA-014 | AC-014.1–014.3 | `itineraryOnlyForAssignedGuide`, `WebPagesIT.detailPagesRender` | — | ✅ |
| REQ-VIA-015 | AC-015.1, 015.2 | `itineraryOnlyForAssignedGuide` | — | ✅ |
| REQ-VIA-016 | AC-016.1, 016.2 | `ManagementApiIT.Payments.recordPayment`, `paymentRules` | — | ✅ |
| REQ-VIA-017 | AC-017.1, 017.2 | `ManagementApiIT.Payments.invoice`, `WebPagesIT.invoicePage` | — | ✅ |
| REQ-VIA-018 | AC-018.1 | `ManagementApiIT.Payments.refundPaid` | — | ✅ |
| REQ-VIA-019 | AC-019.1, 019.2 | `ManagementApiIT.Management.discountNeedsApproval`, `discountValidation` | — | ✅ |
| REQ-VIA-020 | AC-020.1 | `ManagementApiIT.Management.advanceException` | — | ✅ |
| REQ-VIA-021 | AC-021.1 | `ManagementApiIT.Management.report`, `WebPagesIT.detailPagesRender` | — | ✅ |
| REQ-VIA-022 | AC-022.1, 022.2 | `ManagementApiIT.Admin.users` | — | ✅ |
| REQ-VIA-023 | AC-023.1 | `ManagementApiIT.Admin.catalog` | — | ✅ |
| REQ-VIA-024 | AC-024.1, 024.2 | `WebPagesIT.publicSite`, `WebPagesIT.registerCustomer` | — | ✅ |
| NFR-VIA-001 | p95 < 300 ms | `load/quote.js` (k6) | 19 | ☐ pendiente |
| NFR-VIA-002 | OIDC y 10 roles | `JwtRoleConverter` + perfil `oidc` (D21) | 1, 2 | ☐ pendiente |
| NFR-VIA-003 | Aviso < 60 s con reintento | `NotificationDispatchTest` | — | ✅ |
| NFR-VIA-004 | Logs sin datos personales · SAST | `logsWithoutPersonalData` · job `sast` (CodeQL, en verde) | — | ✅ |

**Cobertura:** 24 de 24 requisitos funcionales y 4 de 4 no funcionales tienen al menos una prueba automatizada.
