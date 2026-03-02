# Heroku Architect Certification — Learning Tracker

**Exam:** Salesforce Certified Heroku Architect (Plat-Arch-206)
**Started:** 2026-02-23
**Target date:** TBD

---

## Exam Overview

| Detail | Value |
|--------|-------|
| Questions | 60 multiple-choice / multiple-select |
| Time limit | 105 minutes |
| Passing score | 72% (44/60) |
| Fee | $400 USD ($200 retake) |
| Delivery | Proctored (testing center or online) |
| Prerequisites | None formal — 2+ years Heroku experience recommended |

---

## Domains & Progress

### Domain 1: Heroku Platform (10% — ~6 questions)

> Building and deploying apps, buildpacks, slug creation, scaling, Elements Marketplace.

| Topic | Status | Notes |
|-------|--------|-------|
| Dynos (web, worker, one-off) | NOT_STARTED | |
| Dyno types (Eco, Basic, Standard, Performance) | NOT_STARTED | |
| Buildpacks & slug compilation | NOT_STARTED | |
| Procfile & process model | NOT_STARTED | |
| Horizontal vs vertical scaling | NOT_STARTED | |
| Elements Marketplace & add-ons | NOT_STARTED | |
| Heroku Stack (OS image) | NOT_STARTED | |
| Deployment methods (Git, Docker, GitHub) | NOT_STARTED | |
| PORT binding & config vars | NOT_STARTED | |

**Hands-on in this project:** Web dyno, worker dyno, Procfile, buildpacks, add-ons, git deploy.

---

### Domain 2: Data (17% — ~10 questions)

> Heroku Postgres, Dataclips, Apache Kafka, Redis, third-party data add-ons.

| Topic | Status | Notes |
|-------|--------|-------|
| Heroku Postgres plans & features | NOT_STARTED | |
| Follower databases (read replicas) | NOT_STARTED | |
| Forking databases | NOT_STARTED | |
| Connection pooling / PgBouncer | NOT_STARTED | |
| Postgres credentials & security | NOT_STARTED | |
| Backups & rollback | NOT_STARTED | |
| Dataclips (SQL sharing/reporting) | NOT_STARTED | |
| Apache Kafka on Heroku | NOT_STARTED | |
| Kafka topics, partitions, consumer groups | NOT_STARTED | |
| Heroku Key-Value Store (Redis) | NOT_STARTED | |
| Redis use cases (caching, sessions, pub/sub) | NOT_STARTED | |
| Add-on sharing between apps | NOT_STARTED | |
| Third-party data add-ons | NOT_STARTED | |

**Hands-on in this project:** Postgres Mini, Redis Mini, CloudAMQP (RabbitMQ).

---

### Domain 3: Security (15% — ~9 questions)

> Private Spaces, VPN/Peering, Common Runtime vs Private Space Runtime, compliance.

| Topic | Status | Notes |
|-------|--------|-------|
| Private Spaces (dedicated runtime) | NOT_STARTED | |
| Common Runtime vs Private Space Runtime | NOT_STARTED | |
| Private Space Peering (VPC peering) | NOT_STARTED | |
| VPN Connections (site-to-site) | NOT_STARTED | |
| Trusted IP Ranges | NOT_STARTED | |
| SSL/TLS & automated certs | NOT_STARTED | |
| Custom domains | NOT_STARTED | |
| Network architecture (LB, ingress/egress) | NOT_STARTED | |

**Hands-on in this project:** SSL (automatic on Heroku), config vars for secrets.

---

### Domain 4: Heroku Enterprise (28% — ~17 questions) ⭐ LARGEST

> Enterprise features, networking, Shield compliance, Enterprise Teams.

| Topic | Status | Notes |
|-------|--------|-------|
| Enterprise Accounts | NOT_STARTED | |
| Enterprise Teams & roles | NOT_STARTED | |
| Member roles (admin, member, viewer) | NOT_STARTED | |
| App access controls & permissions | NOT_STARTED | |
| Heroku Shield overview | NOT_STARTED | |
| Shield Dynos / Postgres / Spaces / KVS | NOT_STARTED | |
| PCI DSS compliance (Shield) | NOT_STARTED | |
| HIPAA compliance (Shield) | NOT_STARTED | |
| SOC 1/2/3 compliance | NOT_STARTED | |
| Identity Federation / SSO (SAML) | NOT_STARTED | |
| Audit logging | NOT_STARTED | |
| GDPR compliance | NOT_STARTED | |
| Enterprise billing & cost management | NOT_STARTED | |
| Heroku Flow in enterprise context | NOT_STARTED | |

**Hands-on in this project:** Enterprise Teams (company account), pipelines.

---

### Domain 5: Architect Applications (15% — ~9 questions)

> Twelve-Factor App, microservices, event-driven architecture, Heroku Flow.

| Topic | Status | Notes |
|-------|--------|-------|
| Twelve-Factor App (all 12 factors) | NOT_STARTED | |
| 1. Codebase | NOT_STARTED | |
| 2. Dependencies | NOT_STARTED | |
| 3. Config | NOT_STARTED | |
| 4. Backing Services | NOT_STARTED | |
| 5. Build, Release, Run | NOT_STARTED | |
| 6. Processes (stateless) | NOT_STARTED | |
| 7. Port Binding | NOT_STARTED | |
| 8. Concurrency | NOT_STARTED | |
| 9. Disposability | NOT_STARTED | |
| 10. Dev/Prod Parity | NOT_STARTED | |
| 11. Logs (event streams) | NOT_STARTED | |
| 12. Admin Processes | NOT_STARTED | |
| Microservices design patterns | NOT_STARTED | |
| Event-driven architecture (Kafka) | NOT_STARTED | |
| Heroku Pipelines (review/staging/prod) | NOT_STARTED | |
| Review Apps | NOT_STARTED | |
| Heroku CI | NOT_STARTED | |
| Heroku Flow (CI/CD workflow) | NOT_STARTED | |

**Hands-on in this project:** 12-factor design, Procfile concurrency, event-driven via RabbitMQ, Papertrail logs.

---

### Domain 6: Integrations (15% — ~9 questions)

> Heroku Connect, Salesforce integration, External IDs, APIs.

| Topic | Status | Notes |
|-------|--------|-------|
| Heroku Connect (bi-directional sync) | NOT_STARTED | |
| External IDs in upsert operations | NOT_STARTED | |
| Sync direction (SF→Heroku, Heroku→SF, both) | NOT_STARTED | |
| Heroku Connect mapping & config | NOT_STARTED | |
| Salesforce REST / SOAP APIs | NOT_STARTED | |
| Platform Events & Change Data Capture | NOT_STARTED | |
| Heroku External Objects (OData) | NOT_STARTED | |
| Salesforce Connect | NOT_STARTED | |
| Canvas Apps | NOT_STARTED | |
| Apex callouts to Heroku | NOT_STARTED | |

**Hands-on in this project:** REST API design (transferable patterns).

---

## Study Resources

### Official
- [ ] [Trailmix: Prepare for Heroku Architecture Credential](https://trailhead.salesforce.com/users/strailhead/trailmixes/prepare-for-your-heroku-architecture-credential)
- [ ] [Heroku Dev Center](https://devcenter.heroku.com/)
- [ ] [The Twelve-Factor App](https://12factor.net/)
- [ ] [Heroku Architecture docs](https://devcenter.heroku.com/categories/heroku-architecture)

### Community
- [ ] [DYDC Exam Guide](https://dineshyadav.com/salesforce-certified-heroku-architect-exam-guide/)
- [ ] [Digital Flask — Passing Experience](https://www.digitalflask.com/blog/my-experience-passing-the-heroku-architect-certification)
- [ ] [Quirky Apex — Passing Experience](https://quirkyapex.com/2019/11/16/my-experience-with-passing-the-heroku-architect-designer-exam/)

---

## Session Log

Track what you learn each session. Update topic statuses above as you go.

| Date | What I Learned | Topics Covered | Time |
|------|---------------|----------------|------|
| 2026-02-23 | Project setup, design document, initial scaffold | Platform basics | — |
| | | | |
