-- One CSV result set for the local validation script. No FPS claim.
WITH cases AS (
  SELECT s.id, s.name, s.ts, s.dur, p.upid
  FROM slice s
  LEFT JOIN process_track pt ON pt.id = s.track_id
  LEFT JOIN thread_track tt ON tt.id = s.track_id
  LEFT JOIN thread th ON th.utid = tt.utid
  JOIN process p ON p.upid = COALESCE(pt.upid, th.upid)
  WHERE s.name IN ('calendar_bench_horizontal_new_months',
                  'calendar_bench_horizontal_repeated', 'calendar_bench_vertical')
    AND p.name = 'io.github.yeiner00.rolendario' AND s.dur > 0
), frames AS (
  SELECT c.id AS case_id, a.* FROM cases c
  JOIN actual_frame_timeline_slice a
    ON a.upid = c.upid AND a.ts >= c.ts AND a.ts < c.ts + c.dur
  WHERE a.layer_name GLOB '*io.github.yeiner00.rolendario.MainActivity*'
)
SELECT 'unique_windows' AS check_name, COUNT(DISTINCT name) AS observed, 3 AS expected FROM cases
UNION ALL SELECT 'window_count', COUNT(*), 3 FROM cases
UNION ALL SELECT 'windows_without_surface_frames', COUNT(*), 0 FROM cases c
  WHERE NOT EXISTS (SELECT 1 FROM frames f WHERE f.case_id = c.id)
UNION ALL SELECT 'frames_without_prediction', COUNT(*), 0 FROM frames f
  WHERE NOT EXISTS (SELECT 1 FROM expected_frame_timeline_slice e
    WHERE e.upid = f.upid AND e.surface_frame_token = f.surface_frame_token AND e.dur > 0)
UNION ALL SELECT 'unfinished_frames', COUNT(*), 0 FROM frames WHERE dur < 0
UNION ALL SELECT 'data_loss_or_errors', COUNT(*), 0 FROM stats
  WHERE value > 0 AND name != 'traced_chunks_discarded'
    AND (severity IN ('data_loss', 'error') OR name GLOB 'traced_buf_*overwritten*'
         OR name GLOB 'traced_buf_*discarded*');
