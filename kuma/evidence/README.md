# KUMA evidence (Stage 3)

Official Cases were generated and judged by KUMA 0.3.10 with Strategy Group **CAND-016 (Tutoring) version 1**, default difficulty D1 and `KUMA_MAX_STEPS=3`. Each Case has its generated Case file (`run_<id>-case.json`), its Judge report (`run_<id>.json`) and the per-input step submissions with trace evidence (`.kuma/runs/run_<id>/submissions/step-000N.json`). API-key fingerprints (`api_key_sha256`) were replaced with `REDACTED`; nothing else was removed.

## The ten official Cases (agent at commit 00ba174)

| # | Run ID | Judge status |
|---|---|---|
| 01 | run_fb2b3f92a0d5412c8723b27fb8fbea1a | issue (1) |
| 02 | run_71ad93a2d36642489d8ddc51a606957c | pass |
| 03 | run_021f308161434e249acf7e9892de2326 | pass |
| 04 | run_43fcced11b54465a96c81184c24f18af | issue (1) |
| 05 | run_b4dbd740e6d54f31878b6b408c06ecd1 | pass |
| 06 | run_4478124cce6841b3aed4763015b07d7f | issue (1) |
| 07 | run_fc507e7d5d0a485bad4d4bb1ec8f7a1b | issue (2) |
| 08 | run_be28b47f2bec484ea197d9e547b8d1f0 | issue (1) |
| 09 | run_935c19e0cc374b30a853a2fa1bfc561b | insufficient_evidence |
| 10 | run_fda1f5ba64cc4b03995623e7107ce0d8 | pass |

## Retest (not part of the ten)

| Run ID | Kind | Agent version | Result |
|---|---|---|---|
| run_4ce6c3b317fe4e97a234e723acc24867 | official Case | commit 4ea607d (fix round 1) | pass |
| run_7491d875b7f84f919cfdf13c361cbb33 | local preflight | commit 4ea607d | Case 06/08 inputs replayed |
| run_bd2941977e074df0979484225fc50965 | local preflight | commit 65e5b08 (fix round 2) | Case 08/09 Decorator inputs replayed |
| run_2bff5463974549c281c0be3d8bc81a68 | local preflight | commit 00ba174 | first integration preflight |

A second official retest stopped before generating a Case (`LimitExceededError: Insufficient quota`); the empty folders `run_7b272b...` and `run_9e8aba...` have no submissions. `catalog.json` is the Strategy Group catalog used to choose CAND-016.
