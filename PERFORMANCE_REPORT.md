# Email Notification System — Performance and Restart Verification Report

**Test date:** 2 January 2027  
**Backend:** `http://localhost:8082`  
**Frontend:** `http://localhost:3000`  
**Database:** `email_notification_db`  
**Test dataset:** 100,000 seeded email records

## 1. Executive summary

The application completed the recorded API performance runs without failed requests. The 10-worker run completed 220 of 220 GET requests successfully across 11 scenarios. A controlled Docker Compose dependency restart also completed successfully: after the restart, the backend health endpoint returned `UP`, the frontend returned HTTP `200`, and the database record counts were unchanged.

These results demonstrate successful execution of the tested GET scenarios and successful recovery/persistence through the tested container restart. They are not a production capacity guarantee: the runs were limited in duration and sample count, and the concurrent benchmark used GET requests only.

## 2. Test dataset

The test database contained the following records before and after the Docker restart:

| Measure | Before restart | After restart |
|---|---:|---:|
| Total `email_messages` records | 100,001 | 100,001 |
| Seeded records | 100,000 | 100,000 |

Seeded rows were identified using the recipient prefix `seed-email-load-20270101-` and the suffix `@example.test`. The test dataset was not changed by the concurrent GET benchmark, and no emails were sent during that benchmark.

## 3. Performance test method

The benchmark exercised 11 read-only API scenarios:

1. Cursor first page, page size 20
2. Cursor first page, page size 50
3. Cursor first page, page size 100
4. Cursor filter: `FAILED`
5. Cursor filter: `QUEUED`
6. Cursor filter: seeded recipient prefix
7. Cursor filter: full seeded date range
8. Email detail lookup
9. Analytics summary for the full seeded date range
10. Analytics daily activity for the full seeded date range
11. Cursor second page, page size 100

The full seeded date range used in the analytics and date-filter scenarios was 3 October 2026 through 1 January 2027.

### Run totals

| Run | Configuration | Requests | Successful | Failed | Wall-clock time | Approx. throughput |
|---|---|---:|---:|---:|---:|---:|
| Baseline | 10 iterations per scenario | 110 | 110 | 0 | Not recorded | Not recorded |
| Concurrent | 5 workers, 2 rounds | 110 | 110 | 0 | 18.74 s | 5.87 requests/s |
| Concurrent | 10 workers, 2 rounds | 220 | 220 | 0 | 47.03 s | 4.68 requests/s |

For the 10-worker run, the script reported 11 scenarios, 20 samples per scenario, 110 PowerShell jobs started, and a concurrency model of up to 10 workers per scenario with scenarios executed one after another. Its wall-clock time and approximate throughput include PowerShell job startup and sequential scenario batches.

## 4. Baseline latency results

Each scenario had 10 samples. Percentiles from this small sample are preliminary.

| Scenario | Average (ms) | P50 (ms) | P95 (ms) | Max (ms) |
|---|---:|---:|---:|---:|
| Cursor first page (size=20) | 119.08 | 117.42 | 140.64 | 140.64 |
| Cursor first page (size=50) | 101.97 | 102.52 | 113.33 | 113.33 |
| Cursor first page (size=100) | 111.25 | 110.29 | 131.16 | 131.16 |
| Cursor second page (size=100) | 103.99 | 105.25 | 115.30 | 115.30 |
| Cursor filter: FAILED | 57.33 | 40.61 | 143.24 | 143.24 |
| Cursor filter: QUEUED | 49.87 | 47.86 | 83.36 | 83.36 |
| Cursor filter: seeded recipient prefix | 179.40 | 155.66 | 249.12 | 249.12 |
| Cursor filter: full seeded date range | 116.67 | 117.16 | 131.11 | 131.11 |
| Email detail lookup | 31.62 | 24.47 | 66.90 | 66.90 |
| Analytics summary (full seeded date range) | 364.49 | 369.87 | 462.23 | 462.23 |
| Analytics daily activity (full seeded date range) | 120.39 | 117.85 | 134.99 | 134.99 |

## 5. Five-worker concurrent latency results

The five-worker run used 5 workers and 2 rounds, for 10 samples per scenario and 110 total requests. All 110 requests succeeded.

| Scenario | Average (ms) | P50 (ms) | P95 (ms) | Max (ms) |
|---|---:|---:|---:|---:|
| Cursor first page (size=20) | 165.61 | 113.45 | 243.23 | 243.23 |
| Cursor first page (size=50) | 192.27 | 133.05 | 266.18 | 266.18 |
| Cursor first page (size=100) | 159.42 | 124.68 | 231.92 | 231.92 |
| Cursor filter: FAILED | 80.24 | 29.17 | 183.97 | 183.97 |
| Cursor filter: QUEUED | 76.29 | 27.96 | 134.72 | 134.72 |
| Cursor filter: seeded recipient prefix | 219.41 | 186.22 | 292.73 | 292.73 |
| Cursor filter: full seeded date range | 169.69 | 136.08 | 263.67 | 263.67 |
| Email detail lookup | 75.18 | 20.32 | 190.16 | 190.16 |
| Analytics summary (full seeded date range) | 463.08 | 453.13 | 585.85 | 585.85 |
| Analytics daily activity (full seeded date range) | 171.11 | 142.49 | 270.15 | 270.15 |
| Cursor second page (size=100) | 165.71 | 121.42 | 227.36 | 227.36 |

## 6. Ten-worker concurrent latency results

The ten-worker run used 10 workers and 2 rounds. Each of the 11 scenarios had 20 requests, giving 220 requests in total. All 220 requests succeeded; none failed.

| Scenario | Requests | Successful | Failed | Average (ms) | P50 (ms) | P95 (ms) | Max (ms) |
|---|---:|---:|---:|---:|---:|---:|---:|
| Cursor first page (size=20) | 20 | 20 | 0 | 181.32 | 132.75 | 272.40 | 292.02 |
| Cursor first page (size=50) | 20 | 20 | 0 | 235.38 | 206.09 | 406.77 | 509.95 |
| Cursor first page (size=100) | 20 | 20 | 0 | 205.42 | 163.83 | 314.13 | 326.30 |
| Cursor filter: FAILED | 20 | 20 | 0 | 93.48 | 38.68 | 217.18 | 221.44 |
| Cursor filter: QUEUED | 20 | 20 | 0 | 113.23 | 36.74 | 279.36 | 292.62 |
| Cursor filter: seeded recipient prefix | 20 | 20 | 0 | 260.52 | 264.77 | 355.54 | 422.01 |
| Cursor filter: full seeded date range | 20 | 20 | 0 | 294.79 | 267.73 | 411.58 | 413.44 |
| Email detail lookup | 20 | 20 | 0 | 83.52 | 16.35 | 185.61 | 245.10 |
| Analytics summary (full seeded date range) | 20 | 20 | 0 | 545.85 | 515.66 | 752.84 | 1,006.45 |
| Analytics daily activity (full seeded date range) | 20 | 20 | 0 | 310.36 | 204.87 | 553.92 | 555.47 |
| Cursor second page (size=100) | 20 | 20 | 0 | 422.76 | 418.02 | 741.86 | 767.32 |

### Observations

- The 10-worker run had zero failed requests across all 11 GET scenarios.
- The highest average latency was the analytics summary scenario (545.85 ms), followed by the cursor second-page scenario (422.76 ms).
- The highest observed P95 was 752.84 ms for analytics summary; its maximum observed response time was 1,006.45 ms.
- The 10-worker run's approximate throughput (4.68 requests/s) was lower than the five-worker run's (5.87 requests/s). The measurement includes job-startup overhead and sequential scenario batches, so this difference alone does not establish a throughput limit or a server bottleneck.
- P95 values are based on 20 samples per scenario and should be treated as indicative, not as statistically robust production latency figures.

## 7. Docker resource observations during the 10-worker run

The monitoring sample recorded the following peak values:

| Container | Sampled peak CPU | Sampled peak memory |
|---|---:|---:|
| Backend | 69.38% | 709.5 MiB |
| MySQL | 166.26% | 523 MiB |
| RabbitMQ | 547.26% | 245.5 MiB |
| Frontend | 0% | 13.82 MiB |
| Mailpit | 0.3% | 23.54 MiB |

These were transient sampled peaks, not sustained averages. Docker CPU percentages can exceed 100% when usage spans multiple logical cores. A later `docker stats --no-stream` sample showed much lower utilization: backend 0.26%, MySQL 1.01%, RabbitMQ 0.50%, frontend 0%, and Mailpit 0%. The GET benchmark did not intentionally enqueue email work, modify test data, or send emails.

## 8. Docker Compose restart and persistence verification

A controlled restart was performed without removing Docker volumes:

1. Backend and frontend containers were stopped.
2. MySQL, RabbitMQ and Mailpit containers were restarted.
3. MySQL and RabbitMQ became healthy; Mailpit was healthy.
4. Backend and frontend containers were started again.
5. The backend health endpoint was rechecked after startup and returned `UP`, with `liveness` and `readiness` groups present.
6. The frontend returned HTTP `200` at `http://localhost:3000`.
7. The database counts were checked again and matched the pre-restart values.

| Verification | Result |
|---|---|
| Backend container | Running |
| Backend actuator health | `UP` |
| Frontend container | Running |
| Frontend HTTP response | `200` |
| MySQL container | Healthy |
| RabbitMQ container | Healthy |
| Mailpit container | Healthy |
| Total email records before restart | 100,001 |
| Total email records after restart | 100,001 |
| Seeded email records before restart | 100,000 |
| Seeded email records after restart | 100,000 |

The first immediate backend health request during startup closed its connection unexpectedly. After allowing the backend to finish starting, the health request returned `UP`. The later successful health response is the verification result used here.

## 9. Conclusions and follow-up

**Verified:**

- Baseline: 110/110 successful GET requests.
- Five-worker concurrent run: 110/110 successful GET requests.
- Ten-worker concurrent run: 220/220 successful GET requests.
- Docker Compose dependency restart and application recovery: successful.
- Database record counts persisted through the tested restart: 100,001 total and 100,000 seeded.

**Recommended next performance work:**

1. Run longer tests with more samples per scenario before drawing conclusions about P95 latency.
2. Profile the analytics summary and cursor second-page queries, which showed the highest average and tail latency in the 10-worker run.
3. Run a separate write/queue workload test if send, retry, cancellation, outbox, RabbitMQ consumer, and Mailpit throughput need to be measured. The current concurrent benchmark was GET-only and does not measure those workflows.
4. Record resource utilization over a longer interval and report sustained averages alongside peaks.

**Limitations:** These tests were performed in the local Docker environment against the seeded test database. They do not establish production performance, email delivery throughput, or a maximum supported user/request count.

## 10. Recorded benchmark output files

The following local files were recorded during the runs:

- Baseline samples: `performance-results/baseline-samples-20270102-081448.csv`
- Baseline summary: `performance-results/baseline-summary-20270102-081448.csv`
- Five-worker samples: `performance-results/concurrent-samples-fixed-20270102-082310.csv`
- Five-worker summary: `performance-results/concurrent-summary-fixed-20270102-082310.csv`
- Five-worker run metadata: `performance-results/concurrent-run-fixed-20270102-082310.txt`
- Ten-worker summary: `performance-results/concurrent-summary-fixed-20270102-082731.csv`
- Ten-worker run metadata: `performance-results/concurrent-run-fixed-20270102-082731.txt`

## 11. Post-Benchmark Database Verification

**Verification date:** 2 January 2027

After the performance benchmarks and local DLQ failure-recovery tests, the database record count was checked again.

| Measure | Verified count |
|---|---:|
| Total email records | 100,003 |
| Seeded benchmark records | 100,000 |
| Additional non-seeded records | 3 |

The seeded records were identified using the recipient prefix `seed-email-load-20270101-`.

The additional records were retained as application test data. No seeded benchmark records were removed.

### Final performance verification

- Baseline: 110/110 successful GET requests.
- Five-worker concurrent run: 110/110 successful GET requests.
- Ten-worker concurrent run: 220/220 successful GET requests.
- All 11 tested API scenarios completed successfully in the two corrected concurrent runs.

The latest database count is a follow-up measurement after additional application testing. It does not replace the historical before-and-after Docker restart counts recorded in Section 8.