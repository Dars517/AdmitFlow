AdmitFlow â€“ Decision Log



Decision 001: Allocation Run Approval



Status: Confirmed

Source: Vikas Jain

Date: 31 December 2026



Confirmed business requirements



1\. Approval applies to the entire allocation run, not individual batch allocations.

2\. Newly generated allocations must remain pending until explicitly approved.

3\. Anita Sharma, the Academic Head, is the designated approver.

4\. Approval must be an explicit action by Anita Sharma.



&#x20;Technical assumptions requiring confirmation



1\. Staff login and authentication implementation have not been finalized.

2\. The technical representation of the Academic Head role has not been finalized.

3\. The mechanism for identifying and authorizing Anita Sharma must be agreed with the team.

4\. The existing `StaffPrincipal` interface will be reused; duplicate authentication components will not be introduced.



&#x20;Implementation considerations



\- Maintain approval status at allocation-run level.

\- Keep allocation lifecycle status separate from approval status.

\- Record the approver's staff ID and approval timestamp.

\- Prevent unauthorized staff from approving allocation runs.

\- Maintain an audit trail of approval decisions.

&#x20;Open questions



\- What is the agreed permission or authority for approving allocation runs?

\- How will Anita Sharma be identified through the eventual authentication implementation?

\- Is rejection required, and if so, what rejection and resubmission rules should apply?




## Decision 002: ASAT Scores, Centre and Allocation Run Scope

**Status:** Client clarification received
**Source:** Vikas Jain
**Date:** 1 January 2027

### Confirmed clarifications and assumptions

1. **ASAT Score Management**
   - ASAT scores are recorded by the academic team.
   - The technical mechanism for storing and entering ASAT scores has not been specified.
   - Design the workflow assuming that the academic team supplies the recorded scores.
   - The storage and entry mechanism remain technical decisions.

2. **Centre Association**
   - Centre is a property of the course offering.
   - Each course offering belongs to exactly one centre.

3. **Allocation Run Scope**
   - Allocation runs must be generated separately for each course and centre combination.
   - Applicants must be grouped by their course offering and centre.
   - Merit ranking and seat allocation must be performed independently for each combination.

### Implementation considerations

- Add centre information to the course-offering data model.
- Support ASAT scores supplied by the academic team.
- Generate separate allocation runs for each course offering.
- Apply Star and Regular batch capacities independently within each run.
- Preserve deterministic ranking and allocation.
- Keep approval at the entire allocation-run level, as specified in Decision 001.

### Open technical questions

- What is the approved mechanism for academic staff to enter or update ASAT scores?
- What validation and audit requirements apply to ASAT score changes?
- What is the agreed database representation for centre information?

## Decision 003: Centre Data Model
**Status:** Confirmed
**Source:** Vikas Jain
**Date:** 1 January 2027
### Confirmed requirements and assumptions

1. An institution can have multiple centres.
2. Each course offering must be linked to exactly one centre.
3. A separate Centres table under each institution will be maintained.
4. Each centre must have a name and location.
5. The exact database table design and implementation are left to the development team.

### Implementation considerations

- Create a separate `centres` table associated with institutions.
- Associate each course offering with exactly one centre.
- Enforce institution-level consistency between centres and course offerings.
- Generate allocation runs independently for each course offering and its associated centre.
- Preserve deterministic merit ranking and seat allocation within each run.

### Open technical decisions

- Exact column names and data types for centre name and location.
- Whether centre location will be stored as a single text field or structured address fields.
- Centre creation, updating and management workflow.

---

## Change Request Log

### CR-001: Top-100 Cross-Centre Scholarship and Laptop Allocation Enhancement

- **Status:** Proposed – Pending final team and client confirmation
- **Received:** 21 December 2026
- **Initial written response:** 22 December 2026
- **Original release date:** 12 January 2027
- **Proposed enhancement date:** 5 February 2027 (subject to final team and client confirmation)
- **Existing release features proposed for removal:** None

#### Requested scope (awaiting final confirmation)

1. Rank the **Top-100 students** across **all centres** after all ASAT tests close.
2. **Highest ASAT score** is ranked first.
3. Ties are broken by **lower `ENROL_NO`**, with a **system-generated student ID** fallback if needed.
4. The **nominal 100% scholarship** replaces existing discounts, while the **applied tuition scholarship remains capped at 60%**.
5. **Laptop allocation** and **student acknowledgement** are tracked separately.

#### Decision status breakdown

| Item | Classification | Status |
| --- | --- | --- |
| Allocation run-level approval by Anita Sharma (`ALLOTMENT_APPROVE`) | Confirmed client decision (Decision 001, 31 Dec 2026) | Confirmed |
| Course offering linked to exactly one centre; separate allocation run per course offering and centre | Confirmed client decision (Decisions 002–003, 1 Jan 2027) | Confirmed |
| Top-100 cross-centre scholarship & laptop tracking scope, 60% tuition cap | Change request received 21 Dec 2026 | Pending final confirmation |
| Enhancement target date: 5 February 2027 | Proposed schedule | Pending team & client approval |
| JWT configuration (`issuer=admitflow`, `audience=admitflow-api`, `HS256`, 30-minute expiry, env-stored key) | Proposed technical choice | Pending team confirmation & ownership |
| `StaffPrincipal` reuse and role/permission persistence design | Proposed technical choice | Pending team confirmation |

