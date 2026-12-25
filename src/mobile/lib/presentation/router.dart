import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../state/session_notifier.dart';
import 'login_screen.dart';
import 'profile_screen.dart';

abstract final class Routes {
  static const start = '/';
  static const login = '/login';
  static const profile = '/profile';
}

/// The session state decides between login and the rest of the app.
final routerProvider = Provider<GoRouter>((ref) {
  final session = ValueNotifier(ref.read(sessionProvider));
  ref.listen(sessionProvider, (_, next) => session.value = next);
  final router = GoRouter(
    refreshListenable: session,
    redirect: (context, state) {
      final location = state.matchedLocation;
      return switch (session.value) {
        SessionState.loading => Routes.start,
        SessionState.signedOut || SessionState.expired => Routes.login,
        SessionState.signedIn =>
          location == Routes.start || location == Routes.login
              ? Routes.profile
              : null,
      };
    },
    routes: [
      GoRoute(
        path: Routes.start,
        builder: (_, _) =>
            const Scaffold(body: Center(child: CircularProgressIndicator())),
      ),
      GoRoute(path: Routes.login, builder: (_, _) => const LoginScreen()),
      GoRoute(path: Routes.profile, builder: (_, _) => const ProfileScreen()),
    ],
  );
  ref.onDispose(() {
    router.dispose();
    session.dispose();
  });
  return router;
});
