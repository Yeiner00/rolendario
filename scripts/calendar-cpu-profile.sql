-- CPU/UI analysis of a trace already accepted by Validate-CalendarTrace.ps1.
-- Run: trace_processor query -f scripts/calendar-cpu-profile.sql <private trace>
-- Phase durations are inclusive and can overlap; never sum them as CPU time.
-- All windows are benchmark windows of this app; startup/settings are excluded.
-- Frame matching uses upid + surface token and the MainActivity surface.
-- Prefetch overlap establishes where Main was occupied before a late callback;
-- it does not prove that disabling prefetch improves an entire gesture.
CREATE PERFETTO TABLE cases AS
SELECT s.name AS case_name,s.ts,s.dur,COALESCE(pt.upid,t.upid) AS upid
FROM slice s LEFT JOIN process_track pt ON pt.id=s.track_id
LEFT JOIN thread_track tt ON tt.id=s.track_id LEFT JOIN thread t ON t.utid=tt.utid
JOIN process p ON p.upid=COALESCE(pt.upid,t.upid)
WHERE s.name GLOB 'calendar_bench_*' AND p.name='io.github.yeiner00.rolendario' AND s.dur>0;
CREATE PERFETTO TABLE phase_slices AS
SELECT c.case_name,c.upid,t.utid,t.tid,p.pid,t.name AS thread,s.*,
CASE
WHEN s.name GLOB 'Choreographer#doFrame [0-9]*' THEN 'UI frame'
WHEN s.name='AndroidOwner:measureAndLayout' THEN 'Compose measure/layout'
WHEN s.name='AndroidOwner:draw' THEN 'Compose draw'
WHEN s.name='Compose:recompose' THEN 'Compose recompose'
WHEN s.name GLOB 'Drawing *' THEN 'RenderThread drawing'
WHEN s.name='eglSwapBuffersWithDamageKHR' THEN 'Swap buffers'
WHEN s.name='postAndWait' THEN 'UI waits render'
WHEN s.name GLOB '*SuspendAll*' THEN 'GC suspend'
WHEN s.name GLOB '*GC*' THEN 'GC'
WHEN s.name='binder transaction' AND t.tid=p.pid THEN 'UI binder'
WHEN s.name GLOB 'compose:lazy:prefetch*' THEN s.name
ELSE NULL END AS phase
FROM cases c JOIN thread t ON t.upid=c.upid JOIN process p ON p.upid=c.upid
JOIN thread_track tt ON tt.utid=t.utid JOIN slice s ON s.track_id=tt.id
WHERE s.ts>=c.ts AND s.ts<c.ts+c.dur AND s.dur>0;
CREATE PERFETTO TABLE ui_frames AS
SELECT x.case_name,x.upid,x.utid,x.id,x.ts,x.dur,a.jank_type,a.surface_frame_token,e.ts AS expected_ts,e.dur AS expected_dur
FROM phase_slices x JOIN actual_frame_timeline_slice a
ON a.upid=x.upid AND a.surface_frame_token=CAST(SUBSTR(x.name,23) AS INT)
JOIN expected_frame_timeline_slice e ON e.upid=a.upid AND e.surface_frame_token=a.surface_frame_token
WHERE x.phase='UI frame' AND a.layer_name GLOB '*io.github.yeiner00.rolendario.MainActivity*';
CREATE PERFETTO TABLE frame_phases AS
SELECT f.id,f.case_name,f.ts,f.dur,f.jank_type,f.expected_ts,f.expected_dur,
SUM(CASE WHEN x.phase='Compose measure/layout' THEN x.dur ELSE 0 END) AS layout_ns,
SUM(CASE WHEN x.phase='Compose draw' THEN x.dur ELSE 0 END) AS draw_ns,
SUM(CASE WHEN x.phase='Compose recompose' THEN x.dur ELSE 0 END) AS recompose_ns,
SUM(CASE WHEN x.phase='UI waits render' THEN x.dur ELSE 0 END) AS render_wait_ns,
SUM(CASE WHEN x.phase='UI binder' THEN x.dur ELSE 0 END) AS binder_ns
FROM ui_frames f LEFT JOIN phase_slices x ON x.utid=f.utid AND x.ts>=f.ts AND x.ts+x.dur<=f.ts+f.dur
AND x.phase IN ('Compose measure/layout','Compose draw','Compose recompose','UI waits render','UI binder')
GROUP BY f.id;
WITH ranked AS (
SELECT *,ROW_NUMBER() OVER(PARTITION BY case_name,phase ORDER BY dur) rn,COUNT(*) OVER(PARTITION BY case_name,phase) n
FROM phase_slices WHERE phase IS NOT NULL)
SELECT case_name,phase,COUNT(*) AS samples,ROUND(SUM(dur)/1e6,3) total_ms,
ROUND(MAX(CASE WHEN rn=CAST((n-1)*.50 AS INT)+1 THEN dur END)/1e6,3) p50_ms,
ROUND(MAX(CASE WHEN rn=CAST((n-1)*.95 AS INT)+1 THEN dur END)/1e6,3) p95_ms,
ROUND(MAX(dur)/1e6,3) max_ms FROM ranked GROUP BY case_name,phase ORDER BY case_name,total_ms DESC;
SELECT case_name,CASE WHEN jank_type GLOB '*App Deadline Missed*' THEN 'app_miss' ELSE 'no_app_miss' END AS type,
COUNT(*) AS n,ROUND(AVG(dur)/1e6,3) avg_frame_ms,ROUND(AVG(layout_ns)/1e6,3) avg_layout_ms,ROUND(AVG(draw_ns)/1e6,3) avg_draw_ms,
ROUND(AVG(recompose_ns)/1e6,3) avg_recompose_ms,ROUND(AVG(render_wait_ns)/1e6,3) avg_wait_ms,ROUND(AVG(binder_ns)/1e6,3) avg_binder_ms,
ROUND(AVG(ts-expected_ts)/1e6,3) avg_start_delta_ms FROM frame_phases GROUP BY case_name,type;
SELECT case_name,ts,ROUND(dur/1e6,3) frame_ms,ROUND(layout_ns/1e6,3) layout_ms,ROUND(draw_ns/1e6,3) draw_ms,
ROUND(recompose_ns/1e6,3) recompose_ms,ROUND(render_wait_ns/1e6,3) render_wait_ms,ROUND(binder_ns/1e6,3) binder_ms,
ROUND((ts-expected_ts)/1e6,3) start_delta_ms,jank_type FROM frame_phases ORDER BY dur DESC LIMIT 15;
SELECT c.case_name,t.name,st.state,st.io_wait,ROUND(SUM(MIN(st.ts+st.dur,c.ts+c.dur)-MAX(st.ts,c.ts))/1e6,3) overlap_ms
FROM cases c JOIN thread t ON t.upid=c.upid JOIN process p ON p.upid=c.upid JOIN thread_state st ON st.utid=t.utid
WHERE (t.tid=p.pid OR t.name='RenderThread') AND st.dur>0 AND st.ts<c.ts+c.dur AND st.ts+st.dur>c.ts
GROUP BY c.case_name,t.utid,st.state,st.io_wait ORDER BY c.case_name,t.name,overlap_ms DESC;

SELECT f.case_name,COUNT(*) AS matched_frames,SUM(CASE WHEN f.jank_type GLOB '*App Deadline Missed*' THEN 1 ELSE 0 END) AS app_misses,
SUM(CASE WHEN f.jank_type GLOB '*App Deadline Missed*' AND f.ts-f.expected_ts>f.expected_dur THEN 1 ELSE 0 END) AS misses_starting_after_entire_budget
FROM ui_frames f GROUP BY f.case_name;
SELECT f.case_name,f.surface_frame_token,f.jank_type,ROUND((f.ts-f.expected_ts)/1e6,3) AS start_delta_ms,
x.name,ROUND(x.dur/1e6,3) AS prefetch_ms,ROUND((MIN(x.ts+x.dur,f.ts)-MAX(x.ts,f.expected_ts))/1e6,3) AS overlap_before_frame_ms
FROM ui_frames f JOIN phase_slices x ON x.utid=f.utid AND x.ts<f.ts AND x.ts+x.dur>f.expected_ts
WHERE f.ts>f.expected_ts AND x.name='compose:lazy:prefetch:idle_frame'
ORDER BY overlap_before_frame_ms DESC;

-- Delivery counts are normalized by samples when comparing runs. A lower miss
-- count alone can hide a different number of submitted/dropped frames.
SELECT c.case_name, ROUND(c.dur / 1e6, 3) AS window_ms,
COUNT(*) AS surface_samples,
SUM(CASE WHEN a.jank_type GLOB '*App Deadline Missed*' THEN 1 ELSE 0 END) AS app_misses,
SUM(CASE WHEN a.on_time_finish = 0 THEN 1 ELSE 0 END) AS late_finish,
SUM(CASE WHEN a.present_type GLOB '*Dropped*' THEN 1 ELSE 0 END) AS dropped_frames,
SUM(CASE WHEN a.jank_type GLOB '*Buffer Stuffing*' THEN 1 ELSE 0 END) AS buffer_stuffing
FROM cases c JOIN actual_frame_timeline_slice a
ON a.upid = c.upid AND a.ts >= c.ts AND a.ts < c.ts + c.dur
WHERE a.layer_name GLOB '*io.github.yeiner00.rolendario.MainActivity*'
GROUP BY c.case_name ORDER BY c.ts;
