import 'dart:async';

import 'package:flutter/material.dart';

import 'strings.dart';

/// Time since check-in, only for display: worked time is calculated by the server.
class WorkTimer extends StatefulWidget {
  const WorkTimer({
    required this.startedAt,
    required this.clockOffset,
    super.key,
  });

  /// Null when there is no open session.
  final DateTime? startedAt;
  final Duration clockOffset;

  @override
  State<WorkTimer> createState() => _WorkTimerState();
}

class _WorkTimerState extends State<WorkTimer> {
  Timer? _timer;

  @override
  void initState() {
    super.initState();
    _updateTimer();
  }

  @override
  void didUpdateWidget(WorkTimer oldWidget) {
    super.didUpdateWidget(oldWidget);
    _updateTimer();
  }

  void _updateTimer() {
    if (widget.startedAt == null) {
      _timer?.cancel();
      _timer = null;
    } else {
      _timer ??= Timer.periodic(
        const Duration(seconds: 1),
        (_) => setState(() {}),
      );
    }
  }

  @override
  void dispose() {
    _timer?.cancel();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final startedAt = widget.startedAt;
    final elapsed = startedAt == null
        ? Duration.zero
        : DateTime.now().add(widget.clockOffset).difference(startedAt);
    return Text(
      Strings.timer(elapsed.isNegative ? Duration.zero : elapsed),
      style: Theme.of(context).textTheme.displaySmall?.copyWith(
        fontWeight: FontWeight.bold,
        fontFeatures: const [FontFeature.tabularFigures()],
      ),
    );
  }
}
