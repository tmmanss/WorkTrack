import 'package:flutter/material.dart';

import 'strings.dart';

/// Data could not be loaded: the reason and a retry button.
class LoadError extends StatelessWidget {
  const LoadError(this.error, {required this.onRetry, super.key});

  final Object error;
  final VoidCallback onRetry;

  @override
  Widget build(BuildContext context) => Card(
    child: Padding(
      padding: const EdgeInsets.all(16),
      child: Column(
        children: [
          Text(Strings.error(error), textAlign: TextAlign.center),
          const SizedBox(height: 16),
          FilledButton(onPressed: onRetry, child: const Text(Strings.retry)),
        ],
      ),
    ),
  );
}
