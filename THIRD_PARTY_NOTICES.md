# Third-Party Notices

AIKE CRM Community is licensed under the Apache License 2.0. The following direct dependencies are used under their own licenses. This list is a practical summary, not legal advice; review the exact versions in `backend/pom.xml` and `frontend/package-lock.json` before redistribution.

## Backend (Maven)

| Dependency | License |
|---|---|
| Spring Boot / Spring Framework / Spring Security | Apache License 2.0 |
| MyBatis-Plus / mybatis-plus-jsqlparser | Apache License 2.0 |
| JJWT (`io.jsonwebtoken`) | Apache License 2.0 |
| Project Lombok | MIT |
| MySQL Connector/J | GPLv2 with Universal FOSS Exception |
| JUnit 5 / Mockito / AssertJ (test) | Eclipse Public License 2.0 / MIT / Apache 2.0 |

MySQL Connector/J is distributed under GPLv2 with the Universal FOSS Exception. If you redistribute a bundled binary, keep the Connector/J license and exception notice and confirm your distribution meets the FOSS exception terms.

## Frontend (npm)

| Dependency | License |
|---|---|
| Vue, Vue Router, Pinia, Element Plus, Axios, ExcelJS | MIT |
| Vite, `@vitejs/plugin-vue` | MIT |
| Transitive packages | See `frontend/package-lock.json` and each package's license file |

## Asset/brand note

The AIKE name and logo are project identifiers. No separate trademark license is granted by the source-code license; confirm branding requirements before redistributing under the AIKE name.
