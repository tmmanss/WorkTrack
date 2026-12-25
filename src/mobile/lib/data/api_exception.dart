import 'package:dio/dio.dart';

enum ApiErrorKind {
  /// Wrong email or password, or a deactivated account (the server does not tell which).
  invalidCredentials,

  /// The refresh token is no longer valid, the user has to log in again.
  sessionExpired,

  /// The account is not an employee account.
  notEmployee,

  /// No answer from the server: no network, wrong address or timeout.
  unreachable,

  /// The server answered with an unexpected error.
  server,
}

class ApiException implements Exception {
  const ApiException(this.kind);

  /// Maps a failed request that has no special meaning for the caller.
  factory ApiException.from(DioException error) {
    final cause = error.error;
    if (cause is ApiException) {
      return cause;
    }
    return ApiException(
      error.response == null ? ApiErrorKind.unreachable : ApiErrorKind.server,
    );
  }

  final ApiErrorKind kind;

  @override
  String toString() => 'ApiException(${kind.name})';
}
