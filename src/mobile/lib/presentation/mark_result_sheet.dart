import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../data/location_service.dart';
import '../state/mark_notifier.dart';
import '../state/providers.dart';
import 'strings.dart';
import 'theme.dart';

/// Shows the decision of the server or the reason why the mark was not sent.
Future<void> showMarkResult(BuildContext context, MarkState state) =>
    showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      useRootNavigator: true, // also covers the bottom navigation
      builder: (_) => switch (state) {
        MarkDone() => _DoneSheet(state),
        MarkFailed() => _FailedSheet(state),
        _ => const SizedBox.shrink(),
      },
    );

class _DoneSheet extends StatelessWidget {
  const _DoneSheet(this.state);

  final MarkDone state;

  @override
  Widget build(BuildContext context) => _Sheet(
    look: StatusLook.of(state.mark.status),
    title: Strings.resultTitle(state.mark),
    text: Strings.resultText(state.mark),
    actions: [
      FilledButton(
        onPressed: () => Navigator.pop(context),
        child: const Text(Strings.done),
      ),
    ],
  );
}

class _FailedSheet extends ConsumerWidget {
  const _FailedSheet(this.state);

  final MarkFailed state;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final error = state.error;
    final settingsFor = switch (error) {
      LocationException(:final problem)
          when problem != LocationProblem.denied &&
              problem != LocationProblem.notFound =>
        problem,
      _ => null,
    };
    return _Sheet(
      look: StatusLook.problem(
        error is LocationException ? Icons.location_off_outlined : null,
      ),
      title: state.isFinal
          ? Strings.markRefused(state.type)
          : Strings.markNotSent(state.type),
      text: Strings.error(error),
      actions: [
        if (settingsFor != null)
          FilledButton.tonal(
            onPressed: () =>
                ref.read(locationServiceProvider).openSettings(settingsFor),
            child: const Text(Strings.openSettings),
          ),
        if (state.isFinal)
          FilledButton(
            onPressed: () => Navigator.pop(context),
            child: const Text(Strings.done),
          )
        else
          FilledButton(
            onPressed: () {
              Navigator.pop(context);
              ref.read(markProvider.notifier).submit(state.type);
            },
            child: const Text(Strings.retry),
          ),
      ],
    );
  }
}

class _Sheet extends StatelessWidget {
  const _Sheet({
    required this.look,
    required this.title,
    required this.text,
    required this.actions,
  });

  final StatusLook look;
  final String title;
  final String text;
  final List<Widget> actions;

  @override
  Widget build(BuildContext context) => SafeArea(
    child: SingleChildScrollView(
      padding: const EdgeInsets.all(24),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          CircleAvatar(
            radius: 36,
            backgroundColor: look.background,
            child: Icon(look.icon, size: 36, color: look.color),
          ),
          const SizedBox(height: 16),
          Semantics(
            liveRegion: true,
            child: Text(
              title,
              textAlign: TextAlign.center,
              style: Theme.of(
                context,
              ).textTheme.titleLarge?.copyWith(fontWeight: FontWeight.bold),
            ),
          ),
          const SizedBox(height: 8),
          Text(text, textAlign: TextAlign.center),
          for (final action in actions) ...[const SizedBox(height: 12), action],
        ],
      ),
    ),
  );
}
