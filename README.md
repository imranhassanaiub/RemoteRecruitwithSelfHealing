# Remote Recruit UI Automation with Self-Healing Locators

[![UI tests in Docker](https://github.com/imranhassanaiub/RemoteRecruitwithSelfHealing/actions/workflows/ui-tests.yml/badge.svg)](https://github.com/imranhassanaiub/RemoteRecruitwithSelfHealing/actions/workflows/ui-tests.yml)

End-to-end UI tests for the [Remote Recruit](https://dev.remoterecruit.com/) job board (dev environment), built with Java, Selenium WebDriver and TestNG. When an XPath locator breaks, the framework asks an AI model for a replacement and continues the run.

## Contents

- [Tech stack](#tech-stack)
- [Test coverage](#test-coverage)
- [How self-healing works](#how-self-healing-works)
- [Project structure](#project-structure)
- [Getting started](#getting-started)
- [Configuration](#configuration)
- [CI/CD](#cicd)
- [Reports and debugging](#reports-and-debugging)
- [Adding tests](#adding-tests)

## Tech stack

| Area | Tool |
|---|---|
| Language | Java (compiled for release 11; the Docker image uses JDK 21) |
| Browser automation | Selenium WebDriver 4.45.0, Chrome |
| Test runner | TestNG 7.12.0 |
| Build | Maven |
| Self-healing | OpenAI-compatible chat API (Groq by default), OkHttp, jsoup, org.json |
| Execution | Local Chrome, or Docker Compose with Selenium standalone Chrome |
| CI | GitHub Actions, GitHub Container Registry |

## Test coverage

| Test | Scenario |
|---|---|
| `LoginTest.checkLoginPageTitle` | Verify the home page title |
| `LoginTest.logintestjobseeker` | Jobseeker sign-in flow with email and password |
| `LoginTest.logintestemployer` | Employer sign-in flow with email and password |
| `JobPostCreationTest.jobpostcreation` | Employer full-time job post creation flow |

The tests run in the order listed in `src/test/java/SuiteTest.xml` and share one browser session. Job post creation relies on the employer login that runs before it.

Each run of the job post test creates a real post on the dev environment, titled `TestSeleniumJob<random number>`.

## How self-healing works

`SelfHealingDriver` implements `WebDriver`, so both direct `findElement` calls and explicit waits go through it.

1. It tries the original locator for up to 10 seconds, so a slow page is not treated as a broken locator.
2. If the element is still missing and the locator is an XPath, it cleans the page HTML and sends it to the AI model with the broken XPath.
3. It checks that the suggested XPath matches at least one element.
4. It uses the first match and caches the new XPath for the rest of the run.

Healing behaviour:

- Healing applies to XPath locators used to find a single element.
- Each healed XPath is logged with `Healed:`, ready to copy into the page classes.
- If a suggestion matches several elements, the first is used and a `WARNING` is logged for review.
- A rate-limited request is retried once when the provider's wait is 65 seconds or less.

### Data sent to the AI provider

The page HTML is sent to the provider set in `ai.url`. Scripts, styles, SVG, input values and textarea content are removed first. Other page text is sent as it appears, so run healing with test data only, on non-production environments.

## Project structure

```
src/
├── main/
│   ├── java/
│   │   ├── driver/SelfHealingDriver.java   # WebDriver wrapper with healing
│   │   ├── healer/OpenAIHealer.java        # HTML cleanup and AI request
│   │   └── utils/                          # Config, environment and XPath helpers
│   └── resources/config.properties         # Healing and AI provider settings
└── test/java/
    ├── SuiteTest.xml                       # TestNG suite
    └── com/remoterecruit/
        ├── listeners/                      # Failure screenshots, browser shutdown
        ├── pages/                          # Locators per page
        ├── tests/                          # Test classes
        └── utils/                          # Driver setup, URLs, expected text
```

## Getting started

### Prerequisites

- Access to the Remote Recruit dev environment
- An employer test account and a jobseeker test account
- A [Groq API key](https://console.groq.com/keys) (only needed for healing)
- **Docker route:** Docker with Docker Compose
- **Local route:** JDK 11 or later, Maven and Google Chrome

```bash
git clone https://github.com/imranhassanaiub/RemoteRecruitwithSelfHealing.git
cd RemoteRecruitwithSelfHealing
```

### Option A: run with Docker (recommended)

```bash
cp .env.example .env      # then fill in your values
docker compose up --build --abort-on-container-exit --exit-code-from tests
docker compose down
```

To watch the browser, open <http://localhost:7900> while the tests run (password: `secret`, the Selenium image default).

### Option B: run on your machine

The `.env` file is read by Docker Compose only. For a local run, set the variables in your shell or IDE.

```bash
export EMPLOYER_EMAIL="..."
export EMPLOYER_PASSWORD="..."
export JOBSEEKER_EMAIL="..."
export JOBSEEKER_PASSWORD="..."
export GROQ_API_KEY="..."

mvn clean test
```

On Windows PowerShell, use `$env:EMPLOYER_EMAIL="..."` for each variable.

## Configuration

### Environment variables

| Variable | Purpose |
|---|---|
| `EMPLOYER_EMAIL`, `EMPLOYER_PASSWORD` | Employer test account |
| `JOBSEEKER_EMAIL`, `JOBSEEKER_PASSWORD` | Jobseeker test account |
| `GROQ_API_KEY` | AI provider key used for healing |
| `SELENIUM_REMOTE_URL` | Remote browser address. Docker Compose sets it; leave it unset for local Chrome |

Never commit credentials or API keys. `.env` is ignored by git.

### `config.properties`

| Property | Default | Description |
|---|---|---|
| `healing.enabled` | `true` | Turns AI healing on or off |
| `ai.url` | Groq chat completions | Provider endpoint |
| `ai.model` | `openai/gpt-oss-120b` | Model used for healing |
| `ai.key.env` | `GROQ_API_KEY` | **Name** of the variable that holds the key |
| `ai.max.html.chars` | `18000` | Maximum HTML sent per request; longer pages are truncated |

To switch to OpenAI, use the commented block in the same file. For Docker and CI runs, also pass `OPENAI_API_KEY` through `docker-compose.yml` and the workflow.

## CI/CD

The workflow in `.github/workflows/ui-tests.yml` runs on:

- pushes and pull requests to `master`
- manual start from the **Actions** tab
- a `repository_dispatch` event of type `dev-deployed`, so the application's deploy pipeline can trigger the tests

It builds the test image, runs the suite against containerised Chrome, uploads the `reports` folder (kept for 14 days) and, after a passing run on `master`, publishes the image to `ghcr.io/imranhassanaiub/remoterecruit-tests`. Runs are queued one at a time because they share test accounts.

Add these repository secrets under **Settings → Secrets and variables → Actions**: `GROQ_API_KEY`, `EMPLOYER_EMAIL`, `EMPLOYER_PASSWORD`, `JOBSEEKER_EMAIL`, `JOBSEEKER_PASSWORD`.

## Reports and debugging

| Output | Docker / CI | Local |
|---|---|---|
| TestNG / Surefire reports | `reports/surefire/` | `target/surefire-reports/` |
| Failure screenshots | `reports/screenshots/` | `target/screenshots/` |

| Log message or symptom | What to check |
|---|---|
| `No AI key` | Set `GROQ_API_KEY` |
| `Healing FAILED` | Read the reason on the same line, then check the page and locator by hand |
| `page too large, HTML sent to AI was truncated` | The element may be past the limit; raise `ai.max.html.chars` if your plan allows |
| `Skipping AI healing (non-XPath)` | Expected for ID, CSS and other locators |

## Adding tests

1. Add locators to a class in `pages/`. Prefer `id`, `name`, `aria-label` or visible text over absolute paths.
2. Write the test in `tests/`, using `DriverManager.driver` so healing applies.
3. End every test with an assertion on the business outcome.
4. Register new test classes in `SuiteTest.xml`.

## Maintainer

**Imran Hassan**, QA Lead · [@imranhassanaiub](https://github.com/imranhassanaiub)
