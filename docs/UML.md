# RepairLoop – UML diagrams

The diagrams are written in Mermaid, so GitHub renders them directly. To export images for the report, paste a
block into <https://mermaid.live> and download it as PNG or SVG.

Also see: ER diagram and lifecycle state diagram in [ARCHITECTURE.md](ARCHITECTURE.md), table design in
[DATABASE.md](DATABASE.md).

## 1. Use-case diagram

```mermaid
flowchart LR
  Customer((Customer))
  Technician((Technician))
  Admin((Admin))
  Guest((Visitor))

  subgraph RepairLoop
    UC1([Register / sign in])
    UC2([Register a device])
    UC3([Get smart diagnosis])
    UC4([See cost estimate before confirming])
    UC5([Submit repair request])
    UC6([Find compatible spare parts])
    UC7([Compare parts])
    UC8([View ranked technicians])
    UC9([Assign a technician])
    UC10([Approve / reject quotation])
    UC11([Track repair through six stages])
    UC12([Repair vs replace analysis])
    UC13([Review technician])
    UC14([Accept job by inspecting / decline])
    UC15([Send final quotation])
    UC16([Complete repair])
    UC17([Manage catalogue, parts, rules])
    UC18([Manage users, verify technicians])
    UC19([Monitor all repairs / assign])
    UC20([View e-waste impact])
  end

  Guest --- UC1 & UC6 & UC7 & UC12 & UC20
  Customer --- UC2 & UC3 & UC4 & UC5 & UC8 & UC9 & UC10 & UC11 & UC13
  Technician --- UC11 & UC14 & UC15 & UC16
  Admin --- UC17 & UC18 & UC19 & UC9
  UC5 -. includes .-> UC3
  UC5 -. includes .-> UC4
  UC9 -. includes .-> UC8
```

## 2. Class diagram (backend domain and services)

```mermaid
classDiagram
  direction LR
  class User { Long id; String fullName; String email; Role role; boolean enabled; int tokenVersion }
  class Technician { Long id; String businessName; BigDecimal labourRate; int yearsExperience; double avgRating; boolean available; int maxActiveJobs; Set~RepairCategory~ skills }
  class DeviceModel { Long id; DeviceCategory category; String brand; String modelName; BigDecimal replacementCost; Map specs }
  class Device { Long id; String nickname; Integer purchaseYear }
  class Part { Long id; String partNumber; RepairCategory category; PartQuality quality; BigDecimal price; int stock; int warrantyMonths }
  class Compatibility { boolean verified }
  class RepairRequest { Long id; RepairStatus status; RepairCategory primaryCategory; BigDecimal estimatedTotalCost }
  class DiagnosisResult { int rankNo; RepairCategory repairCategory; int confidence; String evidence }
  class TechnicianAssignment { AssignmentStatus status; Double matchScore; BigDecimal estimatedCost; end(outcome, reason) }
  class RepairEstimate { BigDecimal partsCost; BigDecimal labourCost; BigDecimal additionalCharges; BigDecimal totalCost; EstimateStatus status; String inspectionFindings }
  class RepairTracking { RepairStatus fromStatus; RepairStatus toStatus; String note }
  class Review { int rating; String comment }
  class Notification { String title; String message; boolean read }
  class RepairStatus { <<enumeration>> SUBMITTED; TECHNICIAN_ASSIGNED; INSPECTION; QUOTATION_PROVIDED; IN_PROGRESS; COMPLETED; CANCELLED; canTransitionTo(next) boolean }

  User "1" -- "0..1" Technician
  User "1" -- "*" Device : owns
  DeviceModel "1" -- "*" Device
  DeviceModel "*" -- "*" Part : Compatibility
  User "1" -- "*" RepairRequest : submits
  Device "1" -- "*" RepairRequest
  RepairRequest "1" *-- "*" DiagnosisResult
  RepairRequest "1" -- "*" TechnicianAssignment
  Technician "1" -- "*" TechnicianAssignment
  RepairRequest "1" -- "*" RepairEstimate : quotations
  Technician "1" -- "*" RepairEstimate
  RepairRequest "1" *-- "*" RepairTracking
  RepairRequest "1" -- "0..1" Review
  User "1" -- "*" Notification
  RepairRequest --> RepairStatus

  class RepairService { create(); assign(); autoAssign(); decline(); startInspection(); submitQuotation(); approveQuotation(); rejectQuotation(); complete(); cancel() }
  class RepairLifecycleService { transition(r, next, by, note); recordCreated() }
  class CostEstimateService { preview(); estimate(); forTechnician(); compare() }
  class TechnicianService { recommend(r, limit) List~RecommendationDto~ }
  class DiagnosisEngine { diagnose(rules, symptoms, description) }
  class CostEstimator { estimate(Input) Estimate; compare(estimated, quoted) Comparison }
  class TechnicianScorer { rank(Need, candidates) List~Ranked~ }
  class CompatibilityMatcher { match(model, part, record) Match }
  class RepairReplaceCalculator { analyse(...) Result }
  class NotificationService { onStatusChanged(); onTechnicianAssigned(); onQuotationSubmitted() }

  RepairService --> RepairLifecycleService
  RepairService --> CostEstimateService
  RepairService --> TechnicianService
  RepairService --> DiagnosisEngine
  CostEstimateService --> CostEstimator
  TechnicianService --> TechnicianScorer
  RepairLifecycleService ..> NotificationService : StatusChanged event
```

`DiagnosisEngine`, `CostEstimator`, `TechnicianScorer`, `CompatibilityMatcher` and `RepairReplaceCalculator` are
plain Java classes with no Spring or database code, which is why each one has its own unit test.

## 3. Class diagram (frontend)

```mermaid
classDiagram
  direction LR
  class store { configureStore: auth, notifications, compare }
  class authSlice { user; ready; restoreSession(); login(); register(); changePassword(); logoutEverywhere() }
  class notificationsSlice { unread; fetchUnread(); markedRead() }
  class compareSlice { deviceModelId; partIds; togglePart(); clearCompare() }
  class useAuth { <<custom hook>> }
  class useApi { <<custom hook>> data; loading; error; reload() }
  class useRepairPreview { <<custom hook>> diagnosis; estimate }
  class useDebouncedValue { <<custom hook>> }
  class NewRepair { <<page>> }
  class RepairDetail { <<page>> }
  class PartsFinder { <<page>> }
  class Impact { <<page>> }
  class CostBreakdown { <<component>> estimate }
  class CostComparisonTable { <<component>> comparison }
  class DiagnosisList { <<component>> findings }
  class RecommendationCard { <<component>> rec; onAssign() }
  class StatusTimeline { <<component>> status; tracking }

  store *-- authSlice
  store *-- notificationsSlice
  store *-- compareSlice
  useAuth --> authSlice
  NewRepair --> useRepairPreview
  useRepairPreview --> useDebouncedValue
  NewRepair --> CostBreakdown
  NewRepair --> DiagnosisList
  RepairDetail --> useApi
  RepairDetail --> StatusTimeline
  RepairDetail --> CostBreakdown
  RepairDetail --> CostComparisonTable
  RepairDetail --> DiagnosisList
  RepairDetail --> RecommendationCard
  PartsFinder --> compareSlice
  Impact --> useApi
```

## 4. Sequence diagrams

The two main flows (submitting a repair with a cost estimate, and assignment → inspection → quotation → approval →
completion) are in [ARCHITECTURE.md §4](ARCHITECTURE.md#4-sequences). Sign-in:

```mermaid
sequenceDiagram
  actor U as User
  participant FE as React (Login + authSlice)
  participant AC as AuthController
  participant AS as AuthService
  participant JS as JwtService
  participant DB as MySQL
  U->>FE: email + password
  FE->>AC: POST /api/auth/login
  AC->>AS: login()
  AS->>DB: find user, check lockout
  AS->>AS: BCrypt match (failed attempts counted, lock after 5)
  AS->>JS: issue token (subject, role, token version)
  AC-->>FE: 200 { token, user }
  FE->>FE: store token, dispatch login.fulfilled
  FE->>AC: later requests send Authorization: Bearer token
```
