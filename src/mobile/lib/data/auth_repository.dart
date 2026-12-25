import 'dart:async';

import 'package:dio/dio.dart';

import 'api_exception.dart';
import 'models.dart';
import 'token_storage.dart';

/// Login, token refresh and logout (ADR-9, ADR-13).
class AuthRepository {
  /// [_dio] must not contain [AuthInterceptor]: these calls do not use the access token.
  AuthRepository(this._dio, this._storage);

  final Dio _dio;
  final TokenStorage _storage;
  final _expired = StreamController<void>.broadcast();

  Tokens? _tokens;
  Future<Tokens>? _refreshing;

  /// Fires when the server refuses the refresh token.
  Stream<void> get sessionExpired => _expired.stream;

  String? get accessToken => _tokens?.access;

  /// Loads the saved session; false when there is none.
  Future<bool> restore() async {
    _tokens = await _storage.read();
    return _tokens != null;
  }

  /// The session is saved only after the role check, so an administrator is never signed in here.
  Future<void> login(String email, String password) async {
    final Tokens tokens;
    try {
      final response = await _dio.post<Map<String, dynamic>>(
        '/api/auth/login',
        data: {'email': email, 'password': password},
      );
      tokens = Tokens.fromJson(response.data!);
    } on DioException catch (error) {
      throw error.response?.statusCode == 401
          ? const ApiException(ApiErrorKind.invalidCredentials)
          : ApiException.from(error);
    }
    if (await _role(tokens) != Profile.employeeRole) {
      await _revoke(tokens);
      throw const ApiException(ApiErrorKind.notEmployee);
    }
    await _storage.write(tokens);
    _tokens = tokens;
  }

  Future<String> _role(Tokens tokens) async {
    try {
      final response = await _dio.get<Map<String, dynamic>>(
        '/api/me',
        options: Options(headers: {'Authorization': 'Bearer ${tokens.access}'}),
      );
      return response.data!['role'] as String;
    } on DioException catch (error) {
      throw ApiException.from(error);
    }
  }

  /// All callers share one request: the server closes every session if a refresh token is used twice.
  Future<Tokens> refresh() =>
      _refreshing ??= _refresh().whenComplete(() => _refreshing = null);

  Future<Tokens> _refresh() async {
    final current = _tokens;
    if (current == null) {
      throw const ApiException(ApiErrorKind.sessionExpired);
    }
    try {
      final response = await _dio.post<Map<String, dynamic>>(
        '/api/auth/refresh',
        data: {'refreshToken': current.refresh},
      );
      final tokens = Tokens.fromJson(response.data!);
      _tokens = tokens;
      await _storage.write(tokens);
      return tokens;
    } on DioException catch (error) {
      if (error.response?.statusCode != 401) {
        throw ApiException.from(error);
      }
      await _forget();
      _expired.add(null);
      throw const ApiException(ApiErrorKind.sessionExpired);
    }
  }

  /// Always signs out on the device, even when the server cannot be reached.
  Future<void> logout() async {
    try {
      await _refreshing;
    } on ApiException {
      // The session is closed below anyway.
    }
    final tokens = _tokens;
    await _forget();
    if (tokens != null) {
      await _revoke(tokens);
    }
  }

  Future<void> _revoke(Tokens tokens) async {
    try {
      await _dio.post<void>(
        '/api/auth/logout',
        data: {'refreshToken': tokens.refresh},
      );
    } on DioException {
      // Best effort: the token expires on the server by itself.
    }
  }

  Future<void> _forget() async {
    _tokens = null;
    await _storage.clear();
  }

  void dispose() => _expired.close();
}
