# Player Tracking & Backtesting System

This document describes the Player Tracking, Crowd Analysis, and Backtesting features added to Revolution Tools.

## Overview

These features implement a system to:
1. **Track visible players** in Evolution Gaming roulette UI
2. **Analyze crowd betting patterns** based on observed winner activity
3. **Generate contrarian bets** against crowd positions
4. **Backtest strategies** against historical spin data

---

## Phase 1: Player Tracking & Crowd Analysis

### Core Concept

The theory being tested: If the roulette system optimizes against player bets, tracking where other players are betting (via visible winners) allows positioning against the crowd.

### Components Created

#### Entities
- `TrackedPlayer` - Players observed in the UI with win statistics
- `PlayerWinRecord` - Individual win records for players
- `CrowdSnapshot` - Point-in-time crowd analysis snapshots

#### Enums
- `CrowdSentiment` - CONCENTRATED_NUMBERS, CONCENTRATED_SECTIONS, HIGH_ROLLER_DOMINATED, CHASING_HOT, CHASING_COLD, SCATTERED, UNKNOWN
- `BetStrategy` - CONTRARIAN, FOLLOW_CROWD, FADE_HIGH_ROLLERS, FOLLOW_HIGH_ROLLERS

#### Services
- `PlayerTrackingService` - Record and track player wins
- `CrowdAnalysisService` - Analyze crowd betting patterns
- `ContrarianBetService` - Generate anti-crowd suggestions
- `PlayerWinnerScreenshotService` - Extract winners from screenshots via Claude AI

### API Endpoints

#### Record Player Wins
```bash
# Single winner
POST /api/roulette/sessions/{sessionId}/players/winner
{
  "playerName": "John_88",
  "winningNumber": 17,
  "amountWon": 350.00
}

# Multiple winners from one spin
POST /api/roulette/sessions/{sessionId}/players/winners/batch
{
  "winningNumber": 17,
  "winners": [
    {"playerName": "John_88", "amountWon": 350.00},
    {"playerName": "Sarah_K", "amountWon": 175.00}
  ]
}
```

#### Get Crowd Analysis
```bash
GET /api/roulette/sessions/{sessionId}/crowd-analysis

# Response includes:
# - crowdHotNumbers: Numbers with most winner activity
# - crowdColdNumbers: Numbers crowd is ignoring
# - concentrationScore: 0.0-1.0, higher = more concentrated
# - sentiment: CONCENTRATED_NUMBERS, SCATTERED, etc.
# - highRollerPositions: What high rollers are winning on
```

#### Get Contrarian Suggestions
```bash
# Default contrarian (bet against crowd)
GET /api/roulette/sessions/{sessionId}/suggestions/contrarian

# Specific strategy
GET /api/roulette/sessions/{sessionId}/suggestions/contrarian/strategy?strategy=FADE_HIGH_ROLLERS

# Fade high rollers specifically
GET /api/roulette/sessions/{sessionId}/suggestions/fade-high-rollers
```

#### Screenshot Analysis (Claude AI)
```bash
# Analyze without recording
POST /api/roulette/sessions/{sessionId}/players/from-screenshot
Content-Type: multipart/form-data
screenshot: <file>

# Analyze and record winners
POST /api/roulette/sessions/{sessionId}/players/from-screenshot/record?winningNumber=17
Content-Type: multipart/form-data
screenshot: <file>
```

### Integration with Smart Suggestions

The existing `/suggestions/smart` endpoint now includes:
- `contrarianNumbers` - Numbers the crowd is ignoring
- `crowdSentiment` - Current crowd state
- `highRollerWarnings` - Alerts about big player activity
- `crowdDataAvailable` - Whether enough data exists

---

## Phase 2: Historical Backtesting

### Purpose

Test your contrarian theory against historical data to see if it actually provides an edge over random betting.

### Components Created

#### Entities
- `BacktestSession` - Backtest configuration and aggregate results
- `BacktestRound` - Individual round results during simulation

#### Enums
- `BacktestStrategy` - HOT_NUMBERS, COLD_NUMBERS, CONTRARIAN, FOLLOW_CROWD, FADE_HIGH_ROLLERS, FOLLOW_HIGH_ROLLERS, RANDOM, NEIGHBOR_BETTING, SECTION_BETTING, COMBINED

#### Services
- `BacktestService` - Run simulations and compare strategies

### API Endpoints

#### Run Single Backtest
```bash
POST /api/roulette/backtest/run
{
  "strategy": "CONTRARIAN",
  "historicalSpins": [17, 32, 4, 21, 17, 0, 15, 19, 4, 2, ...],
  "initialBankroll": 1000.00,
  "stakePerNumber": 1.00,
  "numbersPerBet": 6,
  "lookbackSpins": 15
}

# Response includes:
# - finalBankroll, totalProfit, roiPercent
# - wins, losses, winRatePercent
# - peakBankroll, lowestBankroll, maxDrawdownPercent
# - longestWinStreak, longestLoseStreak
# - performanceRating: EXCELLENT, GOOD, NEUTRAL, POOR, TERRIBLE
```

#### Run All Strategies (Key Test!)
```bash
POST /api/roulette/backtest/run-all
{
  "historicalSpins": [17, 32, 4, 21, 17, 0, 15, ...],
  "initialBankroll": 1000.00,
  "stakePerNumber": 1.00,
  "numbersPerBet": 6
}

# Response compares all strategies:
# - Ranks strategies by ROI
# - Shows if CONTRARIAN beats RANDOM
# - Provides analysis summary
```

#### Quick Backtest
```bash
POST /api/roulette/backtest/quick?strategy=CONTRARIAN
Content-Type: application/json
[17, 32, 4, 21, 17, 0, 15, 19, 4, 2, ...]
```

#### Compare Historical Results
```bash
GET /api/roulette/backtest/compare

# Aggregates all previous backtests to show:
# - Average ROI per strategy
# - Average win rate per strategy
# - Best and worst strategies overall
```

#### Get Bankroll Progression
```bash
GET /api/roulette/backtest/{backtestId}/progression

# Returns array of (spinIndex, bankroll) for charting
```

### Available Strategies

| Strategy | Description |
|----------|-------------|
| `HOT_NUMBERS` | Bet on most frequent recent numbers |
| `COLD_NUMBERS` | Bet on numbers that haven't appeared |
| `CONTRARIAN` | Bet against simulated crowd positions |
| `FOLLOW_CROWD` | Bet with simulated crowd positions |
| `FADE_HIGH_ROLLERS` | Bet against simulated high roller positions |
| `FOLLOW_HIGH_ROLLERS` | Follow simulated high roller positions |
| `RANDOM` | Control group - random number selection |
| `NEIGHBOR_BETTING` | Bet on wheel neighbors of recent numbers |
| `SECTION_BETTING` | Bet on hot wheel sections |

### Simulation Logic

The backtest simulates crowd behavior by:
1. Tracking which numbers have been winning (simulating "crowd chasing")
2. For CONTRARIAN: betting on numbers the simulated crowd is NOT hitting
3. For FOLLOW_CROWD: betting on numbers the simulated crowd IS hitting
4. Comparing all strategies against RANDOM to test for edge

---

## Usage Workflow

### Live Play with Crowd Tracking

```bash
# 1. Start a session
POST /api/roulette/sessions
{ "initialBankroll": 500.00 }

# 2. As you play, record winners you see in the Evolution UI
POST /api/roulette/sessions/{id}/players/winner
{ "playerName": "Player1", "winningNumber": 17, "amountWon": 350 }

# 3. After 5+ players and 5+ wins, check crowd analysis
GET /api/roulette/sessions/{id}/crowd-analysis

# 4. Get contrarian suggestions
GET /api/roulette/sessions/{id}/suggestions/contrarian

# 5. Or get integrated suggestions
GET /api/roulette/sessions/{id}/suggestions/smart
```

### Backtesting Your Theory

```bash
# 1. Collect historical spins (from Evolution history or your records)
spins = [17, 32, 4, 21, 17, 0, 15, 19, 4, 2, 25, 34, 6, ...]

# 2. Run all strategies to compare
POST /api/roulette/backtest/run-all
{
  "historicalSpins": spins,
  "initialBankroll": 1000,
  "stakePerNumber": 1,
  "numbersPerBet": 6
}

# 3. Check if CONTRARIAN beats RANDOM
# If contrarianBeatsRandom = true, the theory shows promise
# If false, the theory doesn't hold for this data
```

---

## Metrics Explained

| Metric | Description |
|--------|-------------|
| `ROI %` | Return on investment: (profit / initial bankroll) * 100 |
| `Win Rate %` | Percentage of rounds where at least one number hit |
| `Max Drawdown %` | Largest peak-to-trough decline as percentage |
| `Concentration Score` | 0-1 scale of how clustered crowd bets are (higher = better contrarian signal) |
| `Performance Rating` | EXCELLENT (>10% ROI), GOOD (>0%), NEUTRAL (>-10%), POOR (>-30%), TERRIBLE |

---

## File Structure

```
src/main/java/com/revolution/tools/roulette/
├── controller/
│   ├── PlayerTrackingController.java  [Phase 1]
│   └── BacktestController.java        [Phase 2]
├── dto/
│   ├── request/
│   │   ├── RecordPlayerWinRequest.java
│   │   ├── BatchRecordPlayerWinsRequest.java
│   │   └── BacktestRequest.java
│   └── response/
│       ├── TrackedPlayerResponse.java
│       ├── CrowdAnalysisResponse.java
│       ├── ContrarianSuggestionResponse.java
│       ├── BacktestResultResponse.java
│       └── StrategyComparisonResponse.java
├── entity/
│   ├── TrackedPlayer.java
│   ├── PlayerWinRecord.java
│   ├── CrowdSnapshot.java
│   ├── BacktestSession.java
│   └── BacktestRound.java
├── enums/
│   ├── CrowdSentiment.java
│   ├── BetStrategy.java
│   └── BacktestStrategy.java
├── repository/
│   ├── TrackedPlayerRepository.java
│   ├── PlayerWinRecordRepository.java
│   ├── CrowdSnapshotRepository.java
│   ├── BacktestSessionRepository.java
│   └── BacktestRoundRepository.java
└── service/
    ├── PlayerTrackingService.java
    ├── CrowdAnalysisService.java
    ├── ContrarianBetService.java
    ├── PlayerWinnerScreenshotService.java
    ├── BacktestService.java
    └── impl/
        ├── PlayerTrackingServiceImpl.java
        ├── CrowdAnalysisServiceImpl.java
        ├── ContrarianBetServiceImpl.java
        ├── PlayerWinnerScreenshotServiceImpl.java
        └── BacktestServiceImpl.java
```

---

## Important Notes

1. **Roulette House Edge**: European roulette has a 2.7% house edge. No strategy can overcome this mathematically in the long run.

2. **Theory Testing**: The backtest system lets you test if contrarian betting shows any statistical advantage over random betting. If it doesn't outperform random, the theory doesn't hold.

3. **Sample Size**: More historical spins = more reliable backtest results. Aim for 500+ spins minimum.

4. **Crowd Simulation**: The backtest simulates crowd behavior by assuming players chase recent winners. Real crowd behavior may differ.

5. **Risk Management**: The discipline features (stop-loss, take-profit) remain the most valuable part of this tool regardless of betting strategy.

---

## Phase 3: Data Collection Tools

### Purpose

Make it easy to collect, import, and export spin data for backtesting without manual entry.

### Components Created

#### DTOs
- `ParseHistoryRequest` - Request to parse pasted text
- `BulkImportRequest` - Request for bulk importing with optional player data
- `ParsedHistoryResponse` - Parsed spins with quick statistics
- `SessionExportResponse` - Exported session data

#### Services
- `DataCollectionService` - Parse, import, and export spin data

#### Controller
- `DataCollectionController` - REST endpoints for all data operations

### API Endpoints

#### Quick Paste (Easiest Way!)
```bash
# Just paste numbers from Evolution UI
POST /api/roulette/data/paste
Content-Type: text/plain

17 32 4 21 0 15 19 4 2 25 34 6 27 13 36 11 30 8 23 10

# Response includes:
# - Parsed spins array
# - Quick statistics (hot/cold numbers, color distribution)
# - Backtest-ready JSON format
```

#### Parse with Options
```bash
POST /api/roulette/data/parse
{
  "historyText": "17, 32, 4, 21, 0, 15, 19, 4, 2",
  "delimiter": "auto",
  "reverseOrder": false,
  "description": "Evening session 2024-01-15"
}

# Supported formats:
# - Comma: "17, 32, 4, 21"
# - Space: "17 32 4 21"
# - Newline: "17\n32\n4\n21"
# - Dash: "17-32-4-21"
# - Mixed: "17, 32 4\n21-0 15"
```

#### One-Step Parse & Test
```bash
# Parse and immediately run backtest
POST /api/roulette/data/parse-and-test?strategy=CONTRARIAN
Content-Type: text/plain

17 32 4 21 0 15 19 4 2 25 34 6 27 13 36 11 30 8 23 10 5 24 16 33 1 20 14 31

# Returns backtest results directly!
```

#### One-Step Parse & Compare All
```bash
# Parse and compare all strategies at once!
POST /api/roulette/data/parse-and-compare
Content-Type: text/plain

17 32 4 21 0 15 19 4 2 25 34 6 27 13 36 11 30 8 23 10 5 24 16 33 1 20 14 31

# Returns strategy comparison with:
# - All strategies ranked by ROI
# - contrarianBeatsRandom: true/false
# - Analysis summary
```

#### File Import
```bash
# Import from CSV file
POST /api/roulette/data/import/csv
Content-Type: multipart/form-data
file: spins.csv

# Import from JSON file
POST /api/roulette/data/import/json
Content-Type: multipart/form-data
file: spins.json

# Expected JSON format:
# {"spins": [17, 32, 4, ...]} or just [17, 32, 4, ...]
```

#### Bulk Import with Players
```bash
POST /api/roulette/data/import/bulk
{
  "createSession": true,
  "initialBankroll": 1000,
  "spins": [
    {
      "number": 17,
      "winners": [
        {"playerName": "John_88", "amountWon": 350},
        {"playerName": "Sarah_K", "amountWon": 175}
      ]
    },
    {"number": 32},
    {"number": 4, "winners": [{"playerName": "Mike_99", "amountWon": 280}]}
  ]
}

# Creates session with spins AND player tracking data!
```

#### Export Session
```bash
# Full export with all details
GET /api/roulette/data/export/{sessionId}?details=true&players=true

# Just the spin numbers (for backtesting)
GET /api/roulette/data/export/{sessionId}/spins

# Download as CSV file
GET /api/roulette/data/export/{sessionId}/csv
```

#### Quick Statistics
```bash
# Get stats without saving
POST /api/roulette/data/stats
Content-Type: text/plain

17 32 4 21 0 15 19 4 2 25 34 6 27 13 36 11 30 8 23 10

# Response:
{
  "topNumbers": {"17": 3, "4": 2, "32": 2, ...},
  "missingNumbers": [3, 7, 9, 12, ...],
  "colorDistribution": {"red": 12, "black": 7, "green": 1},
  "longestRepeat": 2,
  "hottestNumber": 17,
  "coldestNumber": 25
}
```

### Typical Workflow

```bash
# 1. Copy history from Evolution UI (Ctrl+C the history panel)

# 2. Paste and test all strategies in one call:
POST /api/roulette/data/parse-and-compare
Content-Type: text/plain

17 32 4 21 0 15 19 4 2 25 34 6 27 13 36 ...

# 3. Check results:
# - bestStrategy: which performed best
# - contrarianBeatsRandom: does your theory work?
# - analysis: summary text

# 4. If you want to save for later:
POST /api/roulette/data/import/bulk
{
  "createSession": true,
  "spins": [{"number": 17}, {"number": 32}, ...]
}

# 5. Export anytime:
GET /api/roulette/data/export/{sessionId}/spins
```

### Updated File Structure

```
src/main/java/com/revolution/tools/roulette/
├── controller/
│   ├── PlayerTrackingController.java  [Phase 1]
│   ├── BacktestController.java        [Phase 2]
│   └── DataCollectionController.java  [Phase 3]
├── dto/
│   ├── request/
│   │   ├── RecordPlayerWinRequest.java
│   │   ├── BatchRecordPlayerWinsRequest.java
│   │   ├── BacktestRequest.java
│   │   ├── ParseHistoryRequest.java      [Phase 3]
│   │   └── BulkImportRequest.java        [Phase 3]
│   └── response/
│       ├── TrackedPlayerResponse.java
│       ├── CrowdAnalysisResponse.java
│       ├── ContrarianSuggestionResponse.java
│       ├── BacktestResultResponse.java
│       ├── StrategyComparisonResponse.java
│       ├── ParsedHistoryResponse.java    [Phase 3]
│       └── SessionExportResponse.java    [Phase 3]
└── service/
    ├── DataCollectionService.java        [Phase 3]
    └── impl/
        └── DataCollectionServiceImpl.java [Phase 3]
```

---

## Complete API Summary

### Data Collection (Phase 3)
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/roulette/data/paste` | Quick paste numbers (text/plain) |
| POST | `/api/roulette/data/parse` | Parse with options (JSON) |
| POST | `/api/roulette/data/parse-and-test` | Parse + backtest one strategy |
| POST | `/api/roulette/data/parse-and-compare` | Parse + compare all strategies |
| POST | `/api/roulette/data/import/csv` | Import from CSV file |
| POST | `/api/roulette/data/import/json` | Import from JSON file |
| POST | `/api/roulette/data/import/bulk` | Bulk import with player data |
| GET | `/api/roulette/data/export/{id}` | Export session as JSON |
| GET | `/api/roulette/data/export/{id}/spins` | Export just spin numbers |
| GET | `/api/roulette/data/export/{id}/csv` | Download as CSV |
| POST | `/api/roulette/data/stats` | Get quick statistics |
| POST | `/api/roulette/data/validate` | Validate spin numbers |

### Backtest (Phase 2)
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/roulette/backtest/run` | Run single strategy backtest |
| POST | `/api/roulette/backtest/run-all` | Compare all strategies |
| POST | `/api/roulette/backtest/quick` | Quick backtest with defaults |
| GET | `/api/roulette/backtest/{id}` | Get backtest results |
| GET | `/api/roulette/backtest/{id}/progression` | Get bankroll chart data |
| GET | `/api/roulette/backtest/compare` | Compare historical results |
| GET | `/api/roulette/backtest/strategy/{strategy}` | Get backtests by strategy |

### Player Tracking (Phase 1)
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/sessions/{id}/players/winner` | Record player win |
| POST | `/sessions/{id}/players/winners/batch` | Record multiple winners |
| GET | `/sessions/{id}/players` | List tracked players |
| GET | `/sessions/{id}/players/high-rollers` | List high rollers |
| GET | `/sessions/{id}/crowd-analysis` | Get crowd analysis |
| GET | `/sessions/{id}/suggestions/contrarian` | Get contrarian suggestions |
| POST | `/sessions/{id}/players/from-screenshot` | Extract winners via AI |
