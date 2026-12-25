import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../data/auth_repository.dart';
import 'providers.dart';

enum SessionState {
  /// The saved session is being read.
  loading,
  signedOut,

  /// Signed out by the server; the login screen explains why.
  expired,
  signedIn,
}

final sessionProvider = NotifierProvider<SessionNotifier, SessionState>(
  SessionNotifier.new,
);

class SessionNotifier extends Notifier<SessionState> {
  late AuthRepository _auth;

  @override
  SessionState build() {
    _auth = ref.watch(authRepositoryProvider);
    final expired = _auth.sessionExpired.listen(
      (_) => state = SessionState.expired,
    );
    ref.onDispose(expired.cancel);
    _restore();
    return SessionState.loading;
  }

  /// Works without a network: tokens are checked by the server with the first request.
  Future<void> _restore() async {
    final restored = await _auth.restore();
    state = restored ? SessionState.signedIn : SessionState.signedOut;
  }

  /// Throws [ApiException] when the login is refused or fails.
  Future<void> login(String email, String password) async {
    await _auth.login(email, password);
    state = SessionState.signedIn;
  }

  Future<void> logout() async {
    await _auth.logout();
    state = SessionState.signedOut;
  }
}
