"""Source checks and arithmetic fixtures for live dashboard histories; no Android rendering."""
import unittest
from collections import deque
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "app/src/main/java/com/karuhundeveloper/androidvps"
SAMPLER = (SOURCE / "core/Metrics.kt").read_text()
UI = (SOURCE / "ui/MetricsView.kt").read_text()


class DashboardMetricsTests(unittest.TestCase):
    def test_history_discards_expired_and_excess_frames(self):
        self.assertIn("val now = SystemClock.elapsedRealtime()", SAMPLER)
        self.assertIn("METRIC_WINDOW_MS = 60_000L", SAMPLER)
        self.assertIn("history.size > 61 || (history.firstOrNull()?.atMs ?: now) < cutoff", SAMPLER)
        def push(queue, timestamp):
            queue.append(timestamp)
            while len(queue) > 61 or queue[0] < timestamp - 60_000:
                queue.popleft()
        frames = deque()
        for t in range(0, 80_000, 500):
            push(frames, t)
        self.assertEqual(len(frames), 61)
        self.assertEqual(frames[-1], 79_500)
        push(frames, 150_000)  # resume after long background gap
        self.assertEqual(list(frames), [150_000])

    def test_missing_first_or_reset_counter_is_not_plotted_as_idle(self):
        self.assertIn("current == null || previous == null || seconds == null || current < previous", SAMPLER)
        self.assertIn("percent(diskUsed, total), rxRate, txRate", SAMPLER)
        self.assertIn("if (value == null) {", UI)
        self.assertIn("connected = false", UI)
        def rate(current, previous, elapsed):
            if current is None or previous is None or elapsed is None or current < previous:
                return None
            return int((current - previous) / elapsed)
        self.assertIsNone(rate(120, None, 1))
        self.assertIsNone(rate(12, 120, 1))
        self.assertEqual(rate(120, 120, 1), 0)
        self.assertEqual(rate(1_100, 100, 2), 500)

    def test_cards_use_independent_series_and_shared_network_scale(self):
        for name in ("MetricFrame::cpuPercent", "MetricFrame::memoryPercent", "MetricFrame::storagePercent",
                     "it.rxRate?.toFloat()", "it.txRate?.toFloat()", "ChartSeries(tx, Success, dashed = true)"):
            self.assertIn(name, UI)
        self.assertIn("val scale = maxOf(1f, rx.filterNotNull().maxOrNull()", UI)
        self.assertIn("set.values.count { it != null } >= 4", UI)

    def test_dashboard_pairs_fit_normal_phones_and_reflow_with_large_fonts(self):
        self.assertIn("val minimumCardWidth = 148.dp * fontScale", UI)
        self.assertIn("if (maxWidth >= minimumCardWidth * 2 + gap)", UI)
        self.assertIn("height(IntrinsicSize.Min)", UI)
        self.assertIn("first(Modifier, false)", UI)
        self.assertIn("second(Modifier, false)", UI)
        for width, font, paired in [(320, 1.0, False), (360, 1.0, True), (390, 1.15, False), (400, 1.15, True),
                                    (390, 1.3, False), (400, 1.5, False), (600, 1.5, True)]:
            with self.subTest(width=width, font=font):
                self.assertEqual(width - 40 >= 2 * 148 * font + 12, paired)
