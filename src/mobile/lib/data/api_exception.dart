import 'package:dio/dio.dart';

enum ApiErrorKind {
  /// Wrong email or password, or a deactivated account (the server does not tell which).
  invalidCredentials,

  /// The refresh token is no longer valid, the user has to log in again.
  sessionExpired,

  /// The account is not an employee account.
  notEmployee,

  /// The request contradicts the state on the server; [ApiException.message] tells the reason.
  conflict,

  /// The account may not do this, for example because it was deactivated.
  forbidden,

  /// No answer from the server: no network, wrong address or timeout.
  unreachable,

  /// The server answered with an unexpected error.
  server,
}

class ApiException implements Exception {
  const ApiException(this.kind, [this.message]);

  /// Maps a failed request that has no special meaning for the caller.
  factory ApiException.from(DioException error) {
    final cause = error.error;
    if (cause is ApiException) {
      return cause;
    }
    final response = error.response;
    return switch (response?.statusCode) {
      null => const ApiException(ApiErrorKind.unreachable),
      403 => const ApiException(ApiErrorKind.forbidden),
      409 => ApiException(ApiErrorKind.conflict, _detail(response!.data)),
      _ => const ApiException(ApiErrorKind.server),
    };
  }

  /// Reason from the problem details of the server (RFC 9457).
  static String? _detail(Object? body) => switch (body) {
    {'detail': final String detail} => detail,
    _ => null,
  };

  final ApiErrorKind kind;
  final String? message;

  @override
  String toString() => 'ApiException(${kind.name})';
}
