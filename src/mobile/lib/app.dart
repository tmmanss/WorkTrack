import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'presentation/router.dart';
import 'presentation/strings.dart';
import 'presentation/theme.dart';

class WorkTrackApp extends ConsumerWidget {
  const WorkTrackApp({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) => MaterialApp.router(
    title: Strings.appName,
    theme: AppTheme.light(),
    routerConfig: ref.watch(routerProvider),
  );
}
