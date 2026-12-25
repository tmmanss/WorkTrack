import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:uuid/uuid.dart';

import '../data/api_exception.dart';
import '../data/attendance_models.dart';
import 'providers.dart';
import 'session_notifier.dart';

sealed class MarkState {
  const MarkState();
}

class MarkIdle extends MarkState {
  const MarkIdle();
}

class MarkInProgress extends MarkState {
  const MarkInProgress(this.type, {required this.sending});

  final MarkType type;

  /// False while the position is being read.
  final bool sending;
}

class MarkDone extends MarkState {
  const MarkDone(this.mark);

  final Mark mark;
}

/// The mark was not confirmed by the server; it stays on screen until it is repeated or cancelled (FR-19).
class MarkFailed extends MarkState {
  const MarkFailed(this.type, this.requestId, this.error);

  final MarkType type;
  final String requestId;
  final Object error;

  /// The login screen explains it, no message is needed here.
  bool get isSessionExpired => switch (error) {
    ApiException(kind: ApiErrorKind.sessionExpired) => true,
    _ => false,
  };

  /// The server refused the mark for a reason that a repetition does not change.
  bool get isFinal => switch (error) {
    ApiException(:final kind) =>
      kind == ApiErrorKind.conflict ||
          kind == ApiErrorKind.forbidden ||
          kind == ApiErrorKind.sessionExpired,
    _ => false,
  };
}

final markProvider = NotifierProvider<MarkNotifier, MarkState>(
  MarkNotifier.new,
);

class MarkNotifier extends Notifier<MarkState> {
  static const _uuid = Uuid();

  /// Changes with every sign-in and sign-out, so a late answer never reaches another user.
  Object _generation = Object();

  @override
  MarkState build() {
    ref.watch(sessionProvider);
    _generation = Object();
    return const MarkIdle();
  }

  /// Reads the position and sends the mark. Repeating a failed mark keeps its request ID, because the
  /// server may have saved it although the answer was lost (FR-17).
  Future<void> submit(MarkType type) async {
    final previous = state;
    if (previous is MarkInProgress) {
      return;
    }
    final requestId =
        previous is MarkFailed && previous.type == type && !previous.isFinal
        ? previous.requestId
        : _uuid.v4();
    final generation = _generation;
    void update(MarkState next) {
      if (generation == _generation) {
        state = next;
      }
    }

    update(MarkInProgress(type, sending: false));
    try {
      final location = await ref.read(locationServiceProvider).read();
      if (generation != _generation) {
        return;
      }
      update(MarkInProgress(type, sending: true));
      final mark = await ref
          .read(attendanceRepositoryProvider)
          .mark(type, requestId, location);
      update(MarkDone(mark));
    } on Exception catch (error) {
      update(MarkFailed(type, requestId, error));
    }
    if (generation == _generation) {
      ref.invalidate(todayProvider);
    }
  }

  void reset() {
    if (state is! MarkInProgress) {
      state = const MarkIdle();
    }
  }
}
