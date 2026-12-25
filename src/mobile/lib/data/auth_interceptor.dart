import 'package:dio/dio.dart';

import 'api_exception.dart';
import 'auth_repository.dart';

/// Adds the access token and, after a 401, refreshes it and repeats the request once (ADR-9).
class AuthInterceptor extends Interceptor {
  AuthInterceptor(this._dio, this._auth);

  static const _header = 'Authorization';
  static const _repeated = 'repeatedAfterRefresh';

  final Dio _dio;
  final AuthRepository _auth;

  @override
  void onRequest(RequestOptions options, RequestInterceptorHandler handler) {
    final token = _auth.accessToken;
    if (token != null) {
      options.headers[_header] = 'Bearer $token';
    }
    handler.next(options);
  }

  @override
  Future<void> onError(
    DioException err,
    ErrorInterceptorHandler handler,
  ) async {
    final request = err.requestOptions;
    if (err.response?.statusCode != 401 || request.extra[_repeated] == true) {
      return handler.next(err);
    }
    try {
      // Another request may have refreshed the token while this one was on its way.
      final token = _auth.accessToken;
      if (token == null || request.headers[_header] == 'Bearer $token') {
        await _auth.refresh();
      }
      request.extra[_repeated] = true;
      handler.resolve(await _dio.fetch<dynamic>(request));
    } on ApiException catch (error) {
      handler.reject(DioException(requestOptions: request, error: error));
    } on DioException catch (error) {
      handler.reject(error);
    }
  }
}
