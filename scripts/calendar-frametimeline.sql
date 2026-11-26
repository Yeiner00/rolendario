-- Local analysis of the runner's named windows only. Warmup, restoration and
-- Settings are excluded. This measures surface presentation, not FrameMetrics
-- TOTAL_DURATION, and provides no before/after performance claim by itself.
CREATE VIEW calendar_cases AS
SELECT s.id, s.name, s.ts, s.dur, COALESCE(pt.upid, th.upid) AS upid
FROM slice s
LEFT JOIN process_track pt ON pt.id = s.track_id
LEFT JOIN thread_track tt ON tt.id = s.track_id
LEFT JOIN thread th ON th.utid = tt.utid
JOIN process p ON p.upid = COALESCE(pt.upid, th.upid)
WHERE s.name IN ('calendar_bench_horizontal_new_months',
                 'calendar_bench_horizontal_repeated', 'calendar_bench_vertical')
  AND p.name = 'io.github.yeiner00.rolendario' AND s.dur > 0;

CREATE VIEW calendar_actual AS
SELECT c.id AS case_id, c.name AS case_name, a.*
FROM calendar_cases c JOIN actual_frame_timeline_slice a
  ON a.upid = c.upid AND a.ts >= c.ts AND a.ts < c.ts + c.dur
WHERE a.layer_name GLOB '*io.github.yeiner00.rolendario.MainActivity*';

-- Match expected schedules by process and surface token. Expose duplicates
-- rather than assuming one prediction row per surface frame.
CREATE VIEW calendar_expected AS
SELECT a.case_id, a.surface_frame_token, MIN(e.dur) AS min_duration,
       MAX(e.dur) AS max_duration, COUNT(*) AS prediction_rows
FROM (SELECT DISTINCT case_id, upid, surface_frame_token FROM calendar_actual) a
JOIN expected_frame_timeline_slice e
  ON e.upid = a.upid AND e.surface_frame_token = a.surface_frame_token
WHERE e.dur > 0
GROUP BY a.case_id, a.surface_frame_token;

SELECT name AS case_name, ROUND(dur / 1e6, 3) AS window_ms,
       (SELECT COUNT(*) FROM calendar_actual a WHERE a.case_id = c.id) AS surface_samples
FROM calendar_cases c ORDER BY ts;

WITH ranked AS (
  SELECT case_id, max_duration,
         ROW_NUMBER() OVER (PARTITION BY case_id ORDER BY max_duration) AS rn,
         COUNT(*) OVER (PARTITION BY case_id) AS n
  FROM calendar_expected
), expected_stats AS (
  SELECT case_id, COUNT(*) AS matched_surface_frames,
         ROUND(MIN(max_duration) / 1e6, 3) AS expected_min_ms,
         ROUND(MAX(CASE WHEN rn = CAST((n - 1) * .50 AS INT) + 1 THEN max_duration END) / 1e6, 3) AS expected_p50_ms,
         ROUND(MAX(CASE WHEN rn = CAST((n - 1) * .95 AS INT) + 1 THEN max_duration END) / 1e6, 3) AS expected_p95_ms,
         ROUND(MAX(max_duration) / 1e6, 3) AS expected_max_ms
  FROM ranked GROUP BY case_id
)
SELECT c.name AS case_name, e.*,
       (SELECT COUNT(*) FROM calendar_expected x WHERE x.case_id = c.id AND x.prediction_rows > 1) AS duplicate_predictions
FROM calendar_cases c LEFT JOIN expected_stats e ON e.case_id = c.id ORDER BY c.ts;

SELECT case_name, COUNT(*) AS surface_samples,
       COUNT(DISTINCT surface_frame_token) AS distinct_surface_frames,
       SUM(CASE WHEN jank_type = 'None' THEN 0 ELSE 1 END) AS janky_surface_samples,
       SUM(CASE WHEN jank_type GLOB '*App Deadline Missed*' THEN 1 ELSE 0 END) AS app_deadline_missed,
       SUM(CASE WHEN on_time_finish = 0 THEN 1 ELSE 0 END) AS late_finish,
       SUM(CASE WHEN dur < 0 THEN 1 ELSE 0 END) AS unfinished_samples
FROM calendar_actual GROUP BY case_id ORDER BY MIN(ts);

SELECT case_name, jank_type, present_type, COUNT(*) AS surface_samples
FROM calendar_actual GROUP BY case_id, jank_type, present_type ORDER BY MIN(ts), jank_type;

-- A zero-row result is expected; nonzero losses invalidate a complete trace
-- conclusion. Also check that all three windows and surface timelines exist.
SELECT name, idx, value, severity, source FROM stats
WHERE value > 0 AND (severity IN ('data_loss', 'error')
                    OR name GLOB 'traced_buf_*overwritten*'
                    OR name GLOB 'traced_buf_*discarded*') ORDER BY name, idx;

-- This is a service-wide counter (GetTraceStats), not a loss count for these
-- session buffers. Retain it as context; inspect per-buffer losses above.
SELECT name, value, severity FROM stats WHERE name = 'traced_chunks_discarded';
