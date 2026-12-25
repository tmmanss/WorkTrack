import 'dart:async';
import 'dart:convert';
import 'dart:typed_data';

import 'package:dio/dio.dart';
import 'package:worktrack_mobile/data/models.dart';
import 'package:worktrack_mobile/data/token_storage.dart';

class MemoryTokenStorage implements TokenStorage {
  MemoryTokenStorage([this.tokens]);

  Tokens? tokens;

  @override
  Future<Tokens?> read() async => tokens;

  @override
  Future<void> write(Tokens tokens) async => this.tokens = tokens;

  @override
  Future<void> clear() async => tokens = null;
}

/// Behaves like the backend for authentication and the profile; refresh tokens work only once.
class FakeServer implements HttpClientAdapter {
  static const email = 'employee@test.example';
  static const password = 'secret-password';

  final requests = <String>[];
  String role = 'EMPLOYEE';
  bool online = true;
  bool failing = false;
  Map<String, dynamic>? schedule = {
    'workingDays': [1, 2, 3, 4, 5],
    'startTime': '09:00',
    'endTime': '18:00',
    'breakMinutes': 60,
  };

  /// When set, answers wait for it.
  Completer<void>? gate;

  int _issued = 0;
  String? validAccess;
  String? validRefresh;

  Tokens issue() {
    _issued++;
    validAccess = 'access-$_issued';
    validRefresh = 'refresh-$_issued';
    return Tokens(access: validAccess!, refresh: validRefresh!);
  }

  int count(String path) => requests.where((item) => item == path).length;

  @override
  Future<ResponseBody> fetch(
    RequestOptions options,
    Stream<Uint8List>? requestStream,
    Future<void>? cancelFuture,
  ) async {
    requests.add(options.path);
    await gate?.future;
    if (!online) {
      throw DioException.connectionError(
        requestOptions: options,
        reason: 'offline',
      );
    }
    if (failing) {
      return _json(500, {});
    }
    final body = options.data as Map<String, dynamic>?;
    switch (options.path) {
      case '/api/auth/login':
        return body!['email'] == email && body['password'] == password
            ? _json(200, issue().toJson())
            : _json(401, {});
      case '/api/auth/refresh':
        return body!['refreshToken'] == validRefresh
            ? _json(200, issue().toJson())
            : _json(401, {});
      case '/api/auth/logout':
        validRefresh = null;
        return _json(204, null);
    }
    if (options.headers['Authorization'] != 'Bearer $validAccess') {
      return _json(401, {});
    }
    return switch (options.path) {
      '/api/me' => _json(200, {
        'fullName': 'Test Employee',
        'email': email,
        'role': role,
        'organization': {'name': 'Test Organization'},
        'workplaces': [
          {
            'name': 'Office',
            'address': 'Astana',
            'radiusMeters': 100.0,
            'active': true,
          },
        ],
      }),
      '/api/me/schedule' =>
        schedule == null ? _json(404, {}) : _json(200, schedule),
      _ => _json(404, {}),
    };
  }

  static ResponseBody _json(int status, Object? body) =>
      ResponseBody.fromString(
        body == null ? '' : jsonEncode(body),
        status,
        headers: {
          Headers.contentTypeHeader: [Headers.jsonContentType],
        },
      );

  @override
  void close({bool force = false}) {}
}
