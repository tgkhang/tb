# Legal, Regulatory & Technical Analysis: NAB "Semi-Statement" Sharing Feature

*Prepared for the NAB StarCamp Innovation Program — Internal Feature Proposal Review*

---

## TL;DR

- **A filtered transaction-history PDF with a header is NOT a legally equivalent substitute for a bank statement** under Australian law for credit, evidentiary, AML/KYC, or audit purposes — but it CAN be made *fit-for-purpose* for many third-party recipients (landlords, visa officers, employers) if NAB markets it as a verifiable "Statement of Account" or "Transactions Report" rather than a "bank statement", and pairs it with cryptographic verification.
- **The QR-code-plus-NAB-verification-portal model is technically and legally sound** under the Electronic Transactions Act 1999 (Cth), APRA CPS 234, and the Australian Privacy Principles — and is in fact *more* secure than today's PDF-statement-by-email norm — provided NAB engineers it with a tamper-evident digital signature, time-bound access, MFA, and a clear "non-statement, NAB-verified" disclaimer.
- **The strategic sweet spot is to position the feature as a competitor/complement to screen-scraping (illion BankStatements.com.au, Yodlee) and a stop-gap for use cases the Consumer Data Right (CDR) does not yet cover** — particularly landlords, immigration, embassies and employers — while explicitly NOT replacing the periodic statement required under Section 33 of the National Credit Code or the formal statement required by APS/CPS record-keeping rules.

---

## Key Findings

1. **No single Australian statute defines a "bank statement" in absolute terms**, but a constellation of laws prescribes mandatory content for *periodic statements of account* — chiefly Section 33 of the National Credit Code (Schedule 1 to the NCCP Act 2009), the ePayments Code, and the Banking Code of Practice 2025. A filtered transaction-history report fails several of those tests (statement number, opening/closing balance for a defined cycle, statement period, issuer attestation), so calling it a "bank statement" creates legal exposure.
2. **Third parties already accept a wide range of bank-issued documents** — "Proof of Balance" letters (CBA, Westpac, NAB, ANZ all offer these), "Transactions Reports" (Westpac), "interim statements", and screen-scraped illion/Yodlee PDFs. There is no statutory list of "approved" documents for landlords, employers or the Department of Home Affairs; acceptance is driven by trust in the issuer and verifiability, not statutory form.
3. **The Consumer Data Right (CDR) is the government-preferred channel**, but it covers only accredited data recipients (ADRs) — landlords, embassies, visa officers, most employers and many small mortgage brokers are NOT accredited and cannot consume CDR data directly. This leaves a large unmet need that NAB's proposed feature could legitimately fill.
4. **The QR-code/portal authentication architecture is a defensible improvement over the status quo** (emailed PDFs that can be edited in Acrobat, screenshots, screen-scraping with shared passwords). It aligns with APRA CPS 234 (multi-factor authentication, integrity controls), APP 11 (security), and the Electronic Transactions Act 1999 (technology-neutral acceptance of e-documents).
5. **Major engineering risks lie in transaction-state management** — NPP/Osko real-time credits, BECS overnight batches, pending vs settled debit-card transactions, FX timing, joint-account consent, dishonoured direct debits, chargebacks and credit-card cycle dates do NOT mirror the immutable end-of-day ledger that drives official statements. A "semi-statement" generated mid-cycle from transaction-history APIs will routinely disagree with the official statement, creating AFCA dispute risk under Section 33 NCC.
6. **AI-driven document fraud (CBA's $1bn alleged mortgage fraud probe, NAB's Penthouse Syndicate $150m matter, AUSTRAC's 2026 guidance)** has *raised*, not lowered, lender appetite for bank-issued, cryptographically verifiable documents. The proposal directly addresses a regulator-acknowledged industry problem.

---

## Details

### QUESTION 1 — Can a filtered transaction history with a header replace a bank statement?

**Short answer: No, not as a legal equivalent — but yes, as a complementary "informational document" if correctly labelled.**

#### 1.1 The legal architecture of "bank statement" in Australia

There is no single defined term "bank statement" in Australian legislation. The concept is built up from overlapping obligations:

| Source | What it requires |
|---|---|
| **Section 33, National Credit Code (Sch 1, NCCP Act 2009)** | For credit contracts: a *periodic statement of account* must be given at least every 40 days (up to 12 months for reverse mortgages). It MUST include: statement period start/end dates, opening and closing balances, all transactions with dates and amounts, interest charged, fees, the annual percentage rate, and any changes to terms. |
| **ePayments Code (ASIC, 2022 update, cl. 6 & cl. 19)** | Subscribers (NAB included) must give consumers statements showing transactions, dates, amounts, transaction types and balances, with prescribed minimum frequency. Cl. 5 requires receipts at the time of transaction. |
| **Corporations Act 2001 (Cth) s 286, s 288, s 1305** | Companies must keep "financial records" for 7 years that *correctly record and explain* transactions (s 286). Books are *prima facie evidence* of matters recorded under s 1305 (Wollongong Coal v NRE Resources [2017] NSWSC 1552). |
| **Income Tax Assessment Act 1936 s 262A** | Records explaining all transactions must be kept for 5 years; ATO accepts electronic records (TR 2005/9). |
| **APRA CPS 220 (Risk Management) & APS 910 (Financial Claims Scheme)** | ADIs must maintain accurate, auditable account records; APS 910 specifies the data fields APRA expects to be reconcilable for FCS payouts within 7 days. |
| **AML/CTF Act 2006 (Cth) s 107** | 7-year record-keeping for transaction records, customer identification, and suspicious matter reports. |
| **Banking Code of Practice 2025 (ABA), cl. 26–28** | Subscribing banks (NAB) must give clear information and statements; Code is contractually binding under cl. 9. |
| **Privacy Act 1988 (Cth) APP 6 & APP 11** | Use/disclosure of personal information must be for the primary purpose or with consent; security must be reasonable. |

Common-law position: under *Foley v Hill* (1848) and reaffirmed in Australian jurisprudence (and discussed in Tyree's analysis of *Tai Hing Cotton Mill* [1986] AC 80 and *Kepitigalla Rubber* [1909] 2 KB 1010), the banker–customer relationship is one of debtor–creditor; a statement is the bank's *acknowledgement of indebtedness* at a moment in time. Verification clauses (the bank's ability to treat statements as conclusive after a reply period) only operate in commercial contexts.

#### 1.2 Mandatory content of a compliant statement

Synthesising s 33 NCC, the ePayments Code, NAB's existing PDF statement template and the ABA Code, a "bank statement" in Australian banking practice is expected to contain:

1. Account holder full legal name(s) and registered address
2. Account number and BSB
3. Account product name (e.g., "NAB Classic Banking")
4. Statement number/sequence (immutable, monotonically increasing)
5. Statement period (defined, non-arbitrary cycle — typically calendar month, quarter, or end of cycle)
6. Opening balance at start of period
7. Chronological transaction listing: date, narration, debit, credit, running balance
8. Closing balance at end of period
9. Interest accrued/applied, fees, government charges
10. Issuer details: "National Australia Bank Limited ABN 12 004 044 937, AFSL/Australian Credit Licence 230686"
11. Issue date and a unique document identifier
12. For credit accounts: APR, comparison rate where applicable, minimum payment due, due date

A NAB Internet Banking *transaction history export* (already available as PDF/CSV/QIF — see NAB's own help page which states the export is "not a statement, just a report of recent activity") lacks items 4, 5 (formally), 9 (often), and 11. NAB itself draws the distinction explicitly in customer documentation.

#### 1.3 Why a filtered transaction history with a header is NOT legally equivalent

- **Statement period integrity**: s 33 NCC presumes a *cycle*. Allowing customers to pick "N–X days" creates user-defined periods that break the audit chain. A landlord receiving a 90-day filtered history cannot independently determine whether transactions outside the window have been hidden or whether a particular cheque was honoured/dishonoured.
- **Statement numbering and sequence**: regulators (ASIC, APRA, ATO) rely on statement sequence to detect tampering; an arbitrary report has no such anchor.
- **Closing balance authority**: a periodic statement attests the balance *as at* the cycle close; transaction histories show running balances that can include pending items.
- **Legal evidentiary status**: under s 1305 Corporations Act and the Evidence Act 1995 (Cth) s 69 (business records exception to hearsay), banks' books are admissible as *prima facie evidence*. A bespoke filtered report is admissible too — but its weight is lower because authenticity is harder to establish without the bank's formal statement template and document control framework.
- **Banking Code of Practice 2025**: cl. 28 obliges banks to give "clear information" on products and services; ASIC's 2024 approval signals that misleading customers about the nature of a document risks an enforceable code breach.
- **Misrepresentation risk**: if the document is *labelled* as a bank statement but is in fact a filtered slice, that is potentially misleading or deceptive conduct under s 12DA ASIC Act, with civil penalty exposure for NAB.

**Conclusion to Q1**: A filtered transaction-history report with a header is *not* a statutory bank statement. It can lawfully co-exist as a "Statement of Account" or "Transactions Report" (the term Westpac uses) provided NAB:
(a) does not call it a "Bank Statement";
(b) labels it clearly ("This is a NAB-verified record of transactions for the period selected by the customer; it is not a periodic statement of account under s 33 of the National Credit Code");
(c) maintains the periodic statement obligation in parallel; and
(d) preserves the audit trail and immutability of the source ledger.

NAB already provides "Proof of Balance" letters and "interest statements" on this same legal footing, so the precedent is solid.

---

### QUESTION 2 — Will third parties accept a NAB-verified semi-statement?

**Short answer: Most will, because most third parties already accept far weaker documents (screenshots, screen-scraped reports, redacted PDFs). NAB-issued, NAB-verifiable documents will generally be accepted MORE readily than today's status quo — but mortgage lenders, embassies and AML-regulated entities will need extra assurance.**

#### 2.1 What each third-party class actually requires

**Department of Home Affairs (visas)**: Home Affairs publishes no prescriptive form for bank statements. For Partner Visas (subclass 820/801, 309/100), evidence of "financial aspects" is one of the four pillars; the Department accepts joint-account statements, transfer logs, and ad-hoc evidence. For Student Visa (subclass 500) and Visitor Visa (subclass 600), applicants must show "genuine access to funds"; statements are routinely accepted in PDF form. For Skilled Migration, savings evidence is largely a settlement-funds declaration. Foreign embassies (e.g., US Consulate Australia for B1/B2) typically require statements on bank letterhead with stamps; a NAB-verifiable QR document would arguably exceed those evidentiary norms.

**Mortgage lenders & brokers (NCCP Act, RG 209)**: Under Chapter 3 NCCP Act and ASIC RG 209.156–159 ("Account statements"), licensees must take reasonable steps to verify a consumer's financial situation. RG 209 (2019) explicitly contemplates that bank statements and digital data capture (Open Banking) are acceptable verification tools. After CBA's $1bn self-reported mortgage-fraud matter (Feb 2026) and NAB's Penthouse Syndicate $150m matter, AUSTRAC and the ABA's joint open letter (2026) have *demanded* "points of truth" — bank-issued, tamper-evident documents are exactly what regulators want. Lenders today rely heavily on illion BankStatements.com.au or Yodlee screen-scraping; a NAB-issued, QR-verifiable document is materially stronger evidence.

**Rental agencies (state law)**: Residential tenancy regulation is state-based — *Residential Tenancies Act 2010* (NSW), *Residential Tenancies Act 1997* (VIC), *Residential Tenancies and Rooming Accommodation Act 2008* (QLD). None mandates a specific form of "bank statement"; agents typically apply a 100-point ID check and accept payslips, bank statements, rental ledgers or Centrelink income statements. Privacy Act 1988 obligations bind agents under APP 6 once collected. A NAB-verified document is essentially a premium offering for this segment.

**Centrelink/Services Australia**: CommBank's own help page directs customers to obtain "a copy of my statement for Centrelink purposes". Centrelink typically requires statements no older than 4 weeks and may request a 3-month period; there is no statutory form. A NAB-verifiable document should be acceptable provided it shows the standard fields.

**ATO**: For tax purposes, s 262A ITAA 1936 (and TR 2005/9) requires *records* — interest summaries, transaction logs and CSV exports are all acceptable. NAB already provides interest statements via the app for tax time.

**Employers (salary verification)**: No statutory requirement; informal practice. NAB-verifiable documents would be useful for confirming salary deposits where payslip alone is insufficient.

**Embassies/foreign consulates**: Highly variable; many still want letterhead and stamps. NAB should ensure the verifiable document includes the NAB ABN, AFSL, and physical address footer.

#### 2.2 Consumer Data Right (CDR) — the government's preferred channel and its limits

Under the **Treasury Laws Amendment (Consumer Data Right) Act 2019** (which inserted Part IVD into the *Competition and Consumer Act 2010*), banking went live for the Big Four on 1 July 2020. The CDR allows consumers to direct data holders (NAB) to share data with **accredited data recipients (ADRs)** registered with the ACCC. Privacy is governed by 13 CDR Privacy Safeguards (parallel to APPs) overseen by the OAIC.

**Why CDR cannot fully replace this proposal**:

- ADRs must be ACCC-accredited and meet onerous information-security and insurance criteria. As of 2026, **landlords, real estate agents, immigration officers, foreign embassies and most employers are NOT and will likely never be accredited**.
- CDR's "trusted adviser" and "CDR Representative" tiers (introduced from 2022 v3 Rules onwards) extend reach — but still require an upstream accredited principal.
- CDR data flows are API-to-API, machine-readable, and not designed for *one-off, document-shaped, human-readable proofs*.
- Joint-account rules (CDR Rules cl. 4A) require disclosure-option management; data sharing for joint accounts requires either pre-approval or co-approval by both account holders.
- Non-bank lenders are scheduled to enter CDR from 13 July 2026 (initial providers) with full Part 4 obligations from 10 May 2027.

**The opportunity**: NAB's proposed feature is the **document-channel analogue of CDR** — same consent-and-share philosophy, but emitting a verifiable document instead of an API stream, for use cases CDR cannot reach.

#### 2.3 NAB's bank liability if a non-standard document is misrepresented or rejected

- **Misleading or deceptive conduct (s 12DA ASIC Act 2001 / s 18 Australian Consumer Law)**: If the document is presented in a way that misleads a recipient about its legal status, NAB faces civil-penalty exposure.
- **Banking Code of Practice 2025 cl. 9**: contractual force of law to customers; cl. 28 obligates clear information.
- **Privacy Act / NDB**: Under the *Privacy Amendment (Notifiable Data Breaches) Act 2017* and Part IIIC of the Privacy Act 1988, an "eligible data breach" likely to result in serious harm must be notified to OAIC and affected individuals. A leaky verification portal that exposes other customers' data triggers the NDB scheme.
- **AFCA**: Customers can complain about bank conduct; AFCA can bind NAB to determinations up to ~$1.263m claim limits.
- **APP 6 (use/disclosure)**: Disclosure to a third party at customer direction is generally lawful (consent), but APP 8 cross-border disclosure rules apply if the recipient (e.g., a foreign embassy) is overseas — NAB remains accountable for the recipient's handling unless an exception applies.

**Conclusion to Q2**: Acceptance is highly likely across most retail use cases (rental, employer, Centrelink, basic visa) and improving in the lender channel as banks pivot away from screen-scraping. The proposal sits in a legitimate gap CDR does not fill. Liability is manageable with correct labelling, robust consent flows, and clear scope-of-use disclaimers.

---

### QUESTION 3 — Does adding a QR code + NAB verification portal (time-limited, SMS OTP, "pending real statement" indicator) make it legally acceptable?

**Short answer: Yes — and arguably *more* legally robust than a paper PDF statement, because it provides independent integrity verification. But the QR architecture must be a *cryptographic* signature, not a bare URL link.**

#### 3.1 Electronic Transactions Act 1999 (Cth) — the foundation

Australia takes a technology-neutral stance. Under s 8 ETA, an electronic communication satisfies a legal requirement to give information *if* the method is reliable and the recipient consents. State equivalents (Electronic Transactions Act 2000 (NSW); Electronic Transactions (Victoria) Act 2000; Electronic Transactions (Queensland) Act 2001 etc.) mirror the federal framework. The 2022 *Corporations Amendment (Meetings and Documents) Act* permanently allowed electronic execution of company documents under s 126 and s 127 Corporations Act.

The three pillars for validity (per *Williams Group Australia v Crocker* [2016] NSWCA 265 and the AG's Department guidance):

1. **Identification of signer + intent** — NAB's digital signature on the document, plus customer authentication via NAB ID, achieves this.
2. **Reliability appropriate to circumstances** — financial-grade cryptographic signatures (X.509 PKI, FIPS 140-2 / NIST-aligned) are well above the bar.
3. **Recipient consent (express or inferred)** — a third party scanning the QR is impliedly consenting to the verification method.

#### 3.2 APRA CPS 234 (Information Security) — engineering requirements

CPS 234 (effective 1 July 2019) requires NAB to maintain information security capability commensurate with vulnerabilities and threats. APRA's April 2025 letter to RSE licensees made multi-factor authentication for "high-risk activities and privileged access" an *explicit* expectation. For this feature, APRA-defensible architecture means:

- TLS 1.3 only on the verification portal
- Cryptographic signing of the verification artefact at generation (HSM-backed)
- Time-bound JWT/access tokens (e.g., 24-hour life)
- SMS OTP is acceptable as a *factor* but APRA increasingly views SMS as the weakest MFA — consider TOTP, push-MFA via NAB app, or email + SMS belt-and-braces. Note APRA has explicitly criticised SMS-only MFA in 2024–2025 superannuation guidance.
- Logging and incident response per CPS 234 cl. 24–25

CPG 234 (the practice guide, June 2019) Attachment C details identity-and-access best practice; the proposal should be benchmarked against it.

#### 3.3 Privacy Act 1988 / Australian Privacy Principles

| APP | Application to feature |
|---|---|
| **APP 1** | NAB's privacy policy must transparently describe the new disclosure mechanism. |
| **APP 5** | Notice of collection — the verification portal collecting third-party scanner data (IP, device) must be disclosed. |
| **APP 6** (use/disclosure) | Disclosure to third parties is for the primary purpose if customer consent is captured at generation. Otherwise it is a secondary purpose requiring an APP 6.2 exception (consent or reasonable expectation). |
| **APP 8** (cross-border) | If a third party (e.g., overseas embassy) is in another country, NAB remains accountable for that recipient's handling unless an exception applies (e.g., consumer consent under APP 8.2(b)). Strongly advise an explicit cross-border disclosure consent at the share-flow step. |
| **APP 11** (security) | Reasonable steps to secure information — the cryptographic + MFA design exceeds typical APP 11 expectations. |

#### 3.4 Notifiable Data Breaches scheme

Under Part IIIC Privacy Act 1988 (inserted by *Privacy Amendment (Notifiable Data Breaches) Act 2017*), NAB must notify OAIC and affected individuals of any "eligible data breach" likely to cause serious harm. The verification portal is a high-value target: design it as a separate trust boundary with limited blast radius (no live ledger access; pre-rendered, signed artefacts only).

#### 3.5 AUSTRAC / AML-CTF Act 2006

The AML/CTF Rules accept original or certified primary/secondary identification documents and electronic verification (e.g., Document Verification Service). A NAB-verifiable transaction document is **secondary identification** at best (not primary photographic ID). Reporting entities relying on the document for KYC must still meet their own ACIP obligations under s 32 AML/CTF Act. The proposal does not solve KYC document needs and should not be marketed as such.

#### 3.6 Evidence Act 1995 (Cth) and tribunals (AFCA, NCAT, VCAT, QCAT)

Section 69 Evidence Act 1995 (Cth) — and parallel state Evidence Acts — admits business records as a hearsay exception. Section 1305 Corporations Act gives books of a company *prima facie* evidentiary weight. A QR-verifiable document with a cryptographic signature provides *better* authenticity proof than a PDF, because tampering is mathematically detectable. Tribunals routinely accept email and PDF evidence today; the proposal raises the floor.

#### 3.7 ASIC RG 221 (Facilitating digital financial services disclosures)

RG 221 endorses electronic delivery of financial-services disclosures by default, provided clear consent and accessible delivery. Aligns with the proposal.

#### 3.8 Australian Standards & precedents

- **AS ISO/IEC 27001** (Information security management) — applicable to the portal.
- **AS ISO/IEC 18004** (QR Code specification) — technical compliance.
- **Digital ID Act 2024 (Cth)** — creates a federated digital identity framework (myGovID rebranded as myID); NAB could in future allow myID-backed verification.
- **Digital statutory declarations (2024)** — Australian Government already accepts QR-verified statutory declarations under the *Statutory Declarations Amendment Act 2023*, an explicit federal precedent for QR-verifiable legal documents.
- **Critically — the QR must encode a digital signature, not just a URL.** As My eQuals (Australian Higher Education credentials) warns: "a QR code that links to a verification page feels like progress... but the QR code itself does not prove that the certificate is genuine; it only proves that someone can host a webpage." NAB must use a *signed-payload* QR (e.g., Qryptal-style or equivalent) so verification works even if the customer is offline or the verifier is on a cloned domain.

**Conclusion to Q3**: With a properly engineered cryptographic-signature-bearing QR (not just a URL), MFA-protected portal, time-bounded access, and APP-compliant consent flows, the design is **legally acceptable and represents best-practice in Australian financial-document authentication**. It would likely be admitted by AFCA, NCAT, VCAT and QCAT and would withstand scrutiny under APP 11 / CPS 234 / NDB / ETA.

---

### QUESTION 4 — Technical and legal challenges in generating the semi-statement

#### 4.1 Account-type heterogeneity

Each NAB product class has different ledger and statement conventions:

- **Transaction accounts (NAB Classic, Smart Access)**: daily settlement; statement cycle typically monthly.
- **Savings accounts (iSaver, Reward Saver)**: monthly cycle with bonus-interest conditional logic; running balance subject to interest accrual.
- **Credit cards**: cycle-based statements with statement closing date, due date, minimum payment, interest free period — a filtered transaction view loses *all* of these.
- **Term deposits**: typically only opening, maturity, interest events — no transaction list.
- **Offset accounts**: balance is a *negative offset* against a home loan; isolated transaction view is misleading.
- **Joint accounts**: see s 4.6 below.
- **Business accounts (NAB Business Everyday, NAB Connect)**: tax invoice attached to monthly statement; GST treatment differs.
- **Foreign Currency Accounts**: NAB explicitly issues these by post; FX revaluation timing complicates intra-cycle balances.

A "semi-statement" feature must implement product-specific templates or risk material misstatement.

#### 4.2 Transaction state and ordering

| Issue | Detail |
|---|---|
| **Pending vs settled** | Card and EFTPOS authorisations sit "pending" for up to 8 days; reversed authorisations may never settle. Customer's view differs from official ledger. |
| **NPP/Osko (real-time)** | Settled in <60 seconds via the RBA's Fast Settlement Service; carry up to 280-character ISO 20022 metadata. Almost always reflected immediately. |
| **BECS direct entry** | Overnight batch; a payment "made" today may not appear on the recipient's statement until tomorrow. |
| **BPAY** | Same-day or next-day depending on biller cut-offs. |
| **Direct debits** | May dishonour 1–3 days after appearing on the customer's view, requiring reversal. |
| **Cheques** | Increasingly rare but still subject to 3-business-day clearance. |
| **Scheduled future payments** | Should be excluded from a historical semi-statement to avoid third-party confusion. |
| **Chargebacks** | Card scheme rules allow chargeback windows of 120 days+; can reverse months-old transactions. |
| **International (SWIFT) payments** | Multi-day correspondent banking flows; FX conversion timing varies; may show in foreign currency on the source side. |
| **Merchant batch settlement** | Card transactions may reflect the merchant batch date, not the actual transaction date. |

Recommendation: the semi-statement should include only **fully settled transactions as at end-of-business yesterday**, with an explicit "transactions occurring after [datetime] are not included" header — and explicitly suppress pending items.

#### 4.3 Time and balance semantics

- **Ledger balance vs available balance**: ledger reflects settled transactions; available reflects ledger less authorisations plus uncleared credits. The semi-statement should report ledger balance with a footnote.
- **Time zone**: NAB customers transact globally; AEST/AEDT cut-off should be the reference.
- **End-of-day batch**: many systems run an EOD process that defines "the day"; intra-day generation creates a moving target.

#### 4.4 Interest, fees, and accruals

Interest accrues daily but typically posts monthly. A 60-day filtered semi-statement spanning a month-end will show one interest credit; a 60-day filter that doesn't will show zero. Recipients comparing two semi-statements may conclude inaccurately about income variability.

#### 4.5 Specifically Australian payment-system considerations

- **NPP** (live since Feb 2018, 25+ million PayIDs registered as of April 2025) — real-time, 24/7, ISO 20022 messaging, cleared via the RBA's Fast Settlement Service. Westpac explicitly warns customers that "as NPP payments are new transaction types and can carry additional data, your bank account statements may look different".
- **BECS** — overnight batch; sunset planned but still dominant for direct-credit and direct-debit volumes.
- **PayTo** — agreement-based real-time pull payments; introduces consent-state to be reflected.
- **BPAY** — biller-mediated; settlement timing varies.
- **eftpos** — domestic card scheme, batch settlement rules.

#### 4.6 Joint accounts and consent

Under the Privacy Act, common law (joint tenancy of the chose in action) and CDR Rules cl. 4A:

- *Either* joint holder can typically request a statement *of the account*, but disclosure to a *third party* via this feature carries risk of breaching the other holder's privacy expectations (cf. JustAnswer commentary; ABA Banking Code 2003 cl. 22 confidentiality duty, retained in 2025 Code).
- **Recommendation**: require co-approval (parallel to CDR's joint-account "co-approval option") before a semi-statement of a joint account can be shared, OR clearly label the document as showing only one holder's perspective.

#### 4.7 Regulatory record-keeping

- **APS 910 (Financial Claims Scheme)** requires ADIs to be able to deliver depositor data to APRA in defined formats within 7 days of activation; the semi-statement system must not interfere with the canonical depositor ledger.
- **Section 286 Corporations Act** — 7-year financial record retention; the semi-statement and verification logs become "financial records" themselves and must be retained.
- **APRA CPS 220 (Risk Management)** — operational risk framework; the new feature requires risk-and-control self-assessment.
- **APRA CPS 230 (Operational Risk Management, effective 1 July 2025)** — material service providers (e.g., the QR signing service) require formal third-party arrangements.

#### 4.8 Edge cases

- **Dishonoured cheques and declined direct debits** — transactions appear and then reverse. The semi-statement must reflect the final state, not interim state.
- **Reversed fraudulent transactions** — could be omitted from a "clean" semi-statement, creating evidence-tampering perception.
- **Closed accounts** — NAB retains 7 years of statements; the feature should support closed-account semi-statements.
- **Deceased estates** — disclosure needs to respect probate process.
- **AFCA/court-ordered freezes** — the system should be able to withhold semi-statement issuance.
- **Mistaken internet payments** (ePayments Code Part E) — recovery process can adjust ledgers post-facto.
- **AFCA precedent**: while there is no published AFCA determination directly on point about "filtered transaction histories", AFCA decisions on disputed statements (s 33(2) NCC notice procedure) consistently reinforce that the bank's official ledger is the authoritative source. AFCA Approach documents on the 2013 Code of Banking Practice and disclosure adequacy reaffirm the importance of clear, complete information.

---

## Recommendations

### Stage 1 (now → 3 months) — Define and Scope

1. **Rename the feature**. Do NOT call it a "semi-statement" externally; this is misleading. Use **"NAB Verified Transactions Report"** or **"NAB Statement of Account (Custom Period)"**. Internal docs can keep "semi-statement".
2. **Build a legal opinion file** covering: ETA 1999, s 33 NCC, ePayments Code, Banking Code of Practice 2025, APPs 1/5/6/8/11, NDB, CPS 234. Engage NAB Legal & Risk and seek pre-clearance from ASIC if novel.
3. **Map third-party acceptance**. Conduct user research with: Department of Home Affairs (visa policy team), ABA member-bank peers, REIA, REINSW, REIV, REIQ, top-10 mortgage aggregators, top-10 employers' payroll partners, two embassies. Establish baseline acceptance percentages.
4. **Decide CDR coexistence strategy**. The feature should be marketed as the *human-readable* counterpart to NAB's existing CDR data-sharing — same trust model, different artefact.

### Stage 2 (3–9 months) — Build with Compliance-by-Design

1. **Cryptographic architecture**: HSM-backed PKI; QR code carries a *signed payload* (per Qryptal/NIST standards), not just a URL. Verification must succeed even if NAB's portal is offline (offline-verifiable signature).
2. **Time-bounded access**: 24-hour default, customer-configurable up to 30 days, hard cap.
3. **Authentication for verifier**: SMS OTP is acceptable but pair with email; consider unauthenticated QR scan returning *attestation only* with sensitive fields masked, and full-detail view requiring OTP.
4. **Joint-account co-approval**: implement consent flow modelled on CDR Rules cl. 4A.
5. **Pending state marker**: prominent header — "**Status: Issued [datetime AEST]. Real periodic statement for this cycle will be issued [date]. This document does NOT replace your s 33 National Credit Code statement.**"
6. **Cross-border disclosure consent**: if the share target is overseas, surface an APP 8 consent screen.
7. **Audit trail**: every share event logged for 7 years per s 286 Corporations Act and AML/CTF Act s 107.
8. **CPS 234 / CPS 230 controls**: include in NAB's annual control attestation; document as a material business activity.
9. **Accessibility**: WCAG 2.1 AA per Banking Code 2025 accessibility uplift.

### Stage 3 (9–18 months) — Pilot, Measure, Iterate

1. **Closed pilot** with a partner aggregator (e.g., Loan Market) and one rental agency platform (e.g., 2Apply, Snug). Measure acceptance rate, fraud-detection delta, customer NPS.
2. **Publish acceptance benchmarks** — comparable to NAB's existing "Proof of Balance" letter usage.
3. **Engage ABA** to seek industry-wide adoption. The ABA's open letter to government (with MFAA, COBA, AFIA, Fintech Australia) post-CBA-fraud explicitly called for "points of truth" — this proposal answers that call.
4. **AFCA notification**: pre-brief AFCA on the new product to align dispute-handling expectations.

### Decision thresholds (when to change course)

- **Stop / redesign** if: <50% acceptance rate among target third parties after 6-month pilot; ASIC issues a no-action expectation rather than approval; APRA flags the architecture under CPS 234 review; NDB-eligible breach in pilot.
- **Scale** if: ≥75% acceptance rate; positive ASIC/AUSTRAC informal feedback; CDR uptake among target third parties remains <10% (confirming the gap thesis); customer NPS ≥+30.
- **Pivot to CDR-channel only** if: target third parties (especially mortgage lenders) become CDR ADRs en masse during 2026–2027 NBL rollout, eroding the "CDR-can't-reach-them" use case.

---

## Caveats

- **The proposal is not currently a published NAB feature**; this analysis is forward-looking and based on the proposal's described architecture. Final compliance assessment depends on engineering specifics that have not been documented here.
- **No reported AFCA, FOS or Banking Code Compliance Committee determination directly addresses "QR-verified semi-statements"** — the regulatory landscape is being inferred from adjacent precedents (CDR, ePayments Code, Banking Code 2025, mortgage-fraud responses). Seek formal legal advice and consider a no-action letter from ASIC.
- **"Filtered for N–X days with header" is materially riskier than "transactions for the period [start, end]"** — fixed-window cycles align better with statement conventions; allow customers to choose start/end dates rather than rolling windows.
- **The Consumer Data Right is moving fast**. Non-bank lenders join from 13 July 2026; energy and (likely) telecommunications follow. Action initiation under the *Treasury Laws Amendment (Consumer Data Right) Act 2022* may dilute the demand for document-shaped artefacts within 24–36 months. Build in option-value to deprecate.
- **APRA's stance on SMS-OTP is hardening**. The April 2025 letter to RSE licensees post-credential-stuffing attacks was a warning shot; a feature anchored on SMS-OTP today may face supervisory pressure tomorrow.
- **Cross-border data transfers under APP 8 are a litigation hotspot post-Optus / Medibank breaches**. If embassies and overseas immigration officers are in scope, treat APP 8 with priority.
- **The ABA Banking Code of Practice 2025 took effect 28 February 2025**; some pre-existing internal NAB documents may still reference the 2021 Code. The 2025 Code's "efficiently, honestly and fairly" obligation (replacing "fair, reasonable and ethical") is now an enforceable code provision — design and customer-comms must meet it.
- **AUSTRAC Tranche 2 reforms** (effective 31 March 2026) restructure AML/CTF programs; Part A/Part B distinction is replaced by integrated programs. Identity-document acceptance rules are evolving — track this if the feature is ever marketed as "ID-grade".
- **Fraud arms race**: AI-generated fake bank statements (CBA $1bn matter, NAB Penthouse Syndicate $150m) make the *upside* of this feature large and the *expected industry receptiveness* high — but also make NAB's own QR-verification a high-value attack target.
- **Final note for the StarCamp pitch**: position this not as "replacing" the bank statement (which it cannot legally do) but as a **trust-by-default, privacy-respecting alternative to screen-scraping** — the same problem CDR solves at the API layer, solved at the document layer for the long tail of recipients CDR cannot reach. This framing is legally defensible, commercially differentiated, and aligned with regulator priorities.
