import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../data/attendance_models.dart';
import '../state/mark_notifier.dart';
import '../state/providers.dart';
import 'load_error.dart';
import 'mark_result_sheet.dart';
import 'mark_status_chip.dart';
import 'strings.dart';
import 'work_timer.dart';

/// Check-in and check-out with one button (FR-12, FR-13, NFR-10).
class HomeScreen extends ConsumerStatefulWidget {
  const HomeScreen({super.key});

  @override
  ConsumerState<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends ConsumerState<HomeScreen> {
  late final AppLifecycleListener _lifecycle;

  @override
  void initState() {
    super.initState();
    _lifecycle = AppLifecycleListener(
      onResume: () => ref.invalidate(todayProvider),
    );
  }

  @override
  void dispose() {
    _lifecycle.dispose();
    super.dispose();
  }

  void _showResult(MarkState? _, MarkState next) {
    final finished =
        next is MarkDone || (next is MarkFailed && !next.isSessionExpired);
    if (finished && mounted) {
      showMarkResult(context, next);
    }
  }

  @override
  Widget build(BuildContext context) {
    ref.listen(markProvider, _showResult);
    final today = ref.watch(todayProvider);
    // A failed mark already explains the problem.
    final markFailed = ref.watch(markProvider) is MarkFailed;
    void reload() {
      ref.invalidate(profileProvider);
      ref.invalidate(todayProvider);
    }

    return Scaffold(
      body: SafeArea(
        child: RefreshIndicator(
          onRefresh: () async {
            ref.invalidate(profileProvider);
            await ref
                .refresh(todayProvider.future)
                .then((_) {}, onError: (_) {});
          },
          child: ListView(
            padding: const EdgeInsets.all(16),
            children: [
              const _Greeting(),
              const SizedBox(height: 16),
              // `value` of a failed AsyncValue throws, `valueOrNull` does not.
              ...switch (today) {
                AsyncValue(valueOrNull: final value?) => [
                  if (today.hasError && !markFailed) ...[
                    LoadError(today.error!, onRetry: reload),
                    const SizedBox(height: 16),
                  ],
                  _StatusCard(value),
                  const SizedBox(height: 16),
                  _MarkButton(value),
                  const SizedBox(height: 16),
                  _TodayCard(value),
                ],
                AsyncError(:final error) => [LoadError(error, onRetry: reload)],
                _ => const [
                  Padding(
                    padding: EdgeInsets.all(48),
                    child: Center(child: CircularProgressIndicator()),
                  ),
                ],
              },
            ],
          ),
        ),
      ),
    );
  }
}

class _Greeting extends ConsumerWidget {
  const _Greeting();

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final theme = Theme.of(context);
    final profile = ref.watch(profileProvider).valueOrNull;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(
          profile?.fullName ?? Strings.appName,
          style: theme.textTheme.headlineSmall?.copyWith(
            fontWeight: FontWeight.bold,
          ),
        ),
        Text(
          profile?.organizationName ?? '',
          style: TextStyle(color: theme.colorScheme.onSurfaceVariant),
        ),
      ],
    );
  }
}

class _StatusCard extends ConsumerWidget {
  const _StatusCard(this.today);

  final TodayAttendance today;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final profile = ref.watch(profileProvider).valueOrNull;
    final session = today.session;
    final workplaces = profile?.workplaces.where((item) => item.active);
    final place =
        session?.workplaceName ??
        workplaces?.map((workplace) => workplace.name).join(', ');
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(20),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(
              session == null
                  ? Strings.notCheckedIn
                  : Strings.workingSince(session.startedAt),
            ),
            WorkTimer(
              startedAt: session?.startedAt,
              clockOffset: today.clockOffset,
            ),
            if (place != null)
              _Detail(
                Icons.location_on_outlined,
                place.isEmpty ? Strings.noWorkplaces : place,
              ),
            if (profile != null)
              _Detail(
                Icons.calendar_today_outlined,
                profile.schedule == null
                    ? Strings.noSchedule
                    : Strings.shift(profile.schedule!),
              ),
          ],
        ),
      ),
    );
  }
}

class _Detail extends StatelessWidget {
  const _Detail(this.icon, this.text);

  final IconData icon;
  final String text;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.only(top: 8),
    child: Row(
      children: [
        Icon(icon, size: 18),
        const SizedBox(width: 8),
        Expanded(child: Text(text)),
      ],
    ),
  );
}

/// The next possible action, or the repetition of a mark that was not sent.
class _MarkButton extends ConsumerWidget {
  const _MarkButton(this.today);

  final TodayAttendance today;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final colors = Theme.of(context).colorScheme;
    final state = ref.watch(markProvider);
    final notifier = ref.read(markProvider.notifier);
    final pending = state is MarkFailed && !state.isFinal ? state : null;
    final type = switch (state) {
      MarkInProgress(:final type) => type,
      _ =>
        pending?.type ??
            (today.session == null ? MarkType.checkIn : MarkType.checkOut),
    };
    return Column(
      children: [
        if (pending != null)
          Padding(
            padding: const EdgeInsets.only(bottom: 12),
            child: Text(Strings.notSent(type), textAlign: TextAlign.center),
          ),
        FilledButton(
          style: FilledButton.styleFrom(
            minimumSize: const Size.fromHeight(68),
            backgroundColor: type == MarkType.checkOut
                ? colors.onSurface
                : null,
            textStyle: const TextStyle(
              fontSize: 20,
              fontWeight: FontWeight.w600,
            ),
          ),
          onPressed: state is MarkInProgress
              ? null
              : () => notifier.submit(type),
          child: switch (state) {
            MarkInProgress(:final sending) => Row(
              mainAxisSize: MainAxisSize.min,
              children: [
                const SizedBox.square(
                  dimension: 22,
                  child: CircularProgressIndicator(strokeWidth: 2.5),
                ),
                const SizedBox(width: 12),
                Text(sending ? Strings.sending : Strings.locating),
              ],
            ),
            _ => Text(pending == null ? Strings.markType(type) : Strings.retry),
          },
        ),
        if (pending != null)
          TextButton(
            onPressed: notifier.reset,
            child: const Text(Strings.cancel),
          ),
      ],
    );
  }
}

class _TodayCard extends StatelessWidget {
  const _TodayCard(this.today);

  final TodayAttendance today;

  @override
  Widget build(BuildContext context) {
    const bold = TextStyle(fontWeight: FontWeight.bold);
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                const Expanded(child: Text(Strings.today, style: bold)),
                Text(Strings.worked(today.workedMinutes), style: bold),
              ],
            ),
            if (today.lateMinutes > 0)
              Padding(
                padding: const EdgeInsets.only(top: 4),
                child: Text(Strings.late(today.lateMinutes)),
              ),
            const SizedBox(height: 8),
            if (today.marks.isEmpty) const Text(Strings.noMarks),
            for (final mark in today.marks)
              Padding(
                padding: const EdgeInsets.symmetric(vertical: 6),
                child: Row(
                  children: [
                    Expanded(child: Text(Strings.markType(mark.type))),
                    MarkStatusChip(mark.status),
                    const SizedBox(width: 12),
                    Text(Strings.time(mark.time), style: bold),
                  ],
                ),
              ),
          ],
        ),
      ),
    );
  }
}
