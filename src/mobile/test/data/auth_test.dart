import 'dart:async';

import 'package:dio/dio.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:worktrack_mobile/data/api_exception.dart';
import 'package:worktrack_mobile/data/auth_interceptor.dart';
import 'package:worktrack_mobile/data/auth_repository.dart';
import 'package:worktrack_mobile/data/profile_repository.dart';

import '../fake_server.dart';

void main() {
  late FakeServer server;
  late MemoryTokenStorage storage;
  late AuthRepository auth;
  late Dio api;

  Dio dio() =>
      Dio(BaseOptions(baseUrl: 'http://test'))..httpClientAdapter = server;

  setUp(() {
    server = FakeServer();
    storage = MemoryTokenStorage();
    auth = AuthRepository(dio(), storage);
    api = dio();
    api.interceptors.add(AuthInterceptor(api, auth));
  });

  Matcher throwsKind(ApiErrorKind kind) =>
      throwsA(isA<ApiException>().having((e) => e.kind, 'kind', kind));

  Future<void> signIn() => auth.login(FakeServer.email, FakeServer.password);

  test('login saves both tokens', () async {
    await signIn();

    expect(storage.tokens!.access, server.validAccess);
    expect(storage.tokens!.refresh, server.validRefresh);
  });

  test('failed login saves nothing and tells the reason', () async {
    await expectLater(
      auth.login(FakeServer.email, 'wrong'),
      throwsKind(ApiErrorKind.invalidCredentials),
    );
    server.online = false;
    await expectLater(signIn(), throwsKind(ApiErrorKind.unreachable));
    server
      ..online = true
      ..failing = true;
    await expectLater(signIn(), throwsKind(ApiErrorKind.server));
    expect(storage.tokens, isNull);
  });

  test('administrator is refused and the server session is closed', () async {
    server.role = 'ADMINISTRATOR';

    await expectLater(signIn(), throwsKind(ApiErrorKind.notEmployee));

    expect(storage.tokens, isNull);
    expect(server.validRefresh, isNull);
  });

  test('parallel requests with an expired token share one refresh', () async {
    await signIn();
    server.validAccess = 'expired';

    final responses = await Future.wait([
      for (var i = 0; i < 5; i++) api.get<Map<String, dynamic>>('/api/me'),
    ]);

    expect(responses.map((response) => response.statusCode), everyElement(200));
    expect(server.count('/api/auth/refresh'), 1);
    expect(storage.tokens!.refresh, server.validRefresh);
  });

  test('late 401 for an old token does not refresh again', () async {
    await signIn();
    final slowAnswer = server.gate = Completer();
    final request = api.get<Map<String, dynamic>>('/api/me');
    while (server.count('/api/me') < 2) {
      await Future<void>.delayed(Duration.zero);
    }
    server.gate = null;
    await auth.refresh();

    slowAnswer.complete();

    expect((await request).statusCode, 200);
    expect(server.count('/api/me'), 3);
    expect(server.count('/api/auth/refresh'), 1);
  });

  test('refused refresh ends the session', () async {
    await signIn();
    final expired = expectLater(auth.sessionExpired, emits(null));
    server
      ..validAccess = null
      ..validRefresh = null;

    await expectLater(
      ProfileRepository(api).load(),
      throwsKind(ApiErrorKind.sessionExpired),
    );

    await expired;
    expect(storage.tokens, isNull);
    expect(server.count('/api/auth/refresh'), 1);
  });

  test('refresh without a network keeps the session', () async {
    await signIn();
    server.online = false;

    await expectLater(auth.refresh(), throwsKind(ApiErrorKind.unreachable));

    expect(storage.tokens, isNotNull);
    server.online = true;
    await auth.refresh();
  });

  test('logout works without a network', () async {
    await signIn();
    server.online = false;

    await auth.logout();

    expect(storage.tokens, isNull);
    expect(auth.accessToken, isNull);
  });

  test('logout during a refresh revokes the newest token', () async {
    await signIn();
    final refreshing = auth.refresh();

    await auth.logout();
    await refreshing;

    expect(server.validRefresh, isNull);
    expect(storage.tokens, isNull);
  });

  test('profile is read with and without a schedule', () async {
    await signIn();
    final profile = await ProfileRepository(api).load();
    expect(profile.organizationName, 'Test Organization');
    expect(profile.workplaces.single.radiusMeters, 100);
    expect(profile.schedule!.workingDays, [1, 2, 3, 4, 5]);

    server.schedule = null;
    expect((await ProfileRepository(api).load()).schedule, isNull);
  });
}
