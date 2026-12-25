import 'dart:async';
import 'dart:convert';
import 'dart:typed_data';

import 'package:dio/dio.dart';
import 'package:worktrack_mobile/data/location_service.dart';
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

  /// Attendance: the next decision, received marks and the open session.
  String markStatus = 'ACCEPTED';
  final marks = <Map<String, dynamic>>[];
  DateTime? sessionStart;
  Map<String, dynamic>? day;

  /// Saves the mark but loses the answer once, like a broken connection.
  bool loseNextAnswer = false;

  int? refuseMarksWith;
  final _saved = <String, Map<String, dynamic>>{};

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
      '/api/attendance/check-in' => _mark('CHECK_IN', body!),
      '/api/attendance/check-out' => _mark('CHECK_OUT', body!),
      '/api/attendance/current' => _json(200, {
        'session': sessionStart == null
            ? null
            : {
                'startedAt': sessionStart!.toIso8601String(),
                'workplaceName': 'Office',
                'checkInStatus': 'ACCEPTED',
              },
      }),
      '/api/attendance/history' => _json(200, {
        'to': '2026-12-25',
        'days': [?day],
      }),
      _ => _json(404, {}),
    };
  }

  ResponseBody _mark(String type, Map<String, dynamic> body) {
    marks.add(body);
    if (refuseMarksWith case final status?) {
      return _json(status, {'detail': 'A work session is already open'});
    }
    final result = _saved.putIfAbsent(body['requestId'] as String, () {
      final now = DateTime.now().toUtc();
      if (markStatus != 'REJECTED') {
        sessionStart = type == 'CHECK_IN' ? now : null;
      }
      return {
        'type': type,
        'status': markStatus,
        'recordedAt': now.toIso8601String(),
        'workplaceName': 'Office',
        'distanceMeters': 333.4,
      };
    });
    if (loseNextAnswer) {
      loseNextAnswer = false;
      throw DioException.connectionError(
        requestOptions: RequestOptions(),
        reason: 'connection lost',
      );
    }
    return _json(200, result);
  }

  int get savedMarks => _saved.length;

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

class FakeLocationService implements LocationService {
  LocationProblem? problem;
  DeviceLocation location = const DeviceLocation(
    latitude: 51.09,
    longitude: 71.418,
    accuracyMeters: 10,
  );
  int reads = 0;
  final openedSettings = <LocationProblem>[];

  @override
  Future<DeviceLocation> read() async {
    reads++;
    if (problem case final problem?) {
      throw LocationException(problem);
    }
    return location;
  }

  @override
  Future<void> openSettings(LocationProblem problem) async =>
      openedSettings.add(problem);
}
