import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:worktrack_mobile/app.dart';
import 'package:worktrack_mobile/presentation/strings.dart';
import 'package:worktrack_mobile/state/providers.dart';

import '../fake_server.dart';

void main() {
  late FakeServer server;
  late MemoryTokenStorage storage;

  setUp(() {
    server = FakeServer();
    storage = MemoryTokenStorage();
  });

  Future<void> startApp(WidgetTester tester) async {
    await tester.pumpWidget(
      ProviderScope(
        key: UniqueKey(),
        overrides: [
          httpClientAdapterProvider.overrideWithValue(server),
          tokenStorageProvider.overrideWithValue(storage),
          locationServiceProvider.overrideWithValue(FakeLocationService()),
        ],
        child: const WorkTrackApp(),
      ),
    );
    await tester.pumpAndSettle();
  }

  Future<void> openProfile(WidgetTester tester) async {
    await tester.tap(find.text(Strings.profile));
    await tester.pumpAndSettle();
  }

  Finder field(String label) => find.widgetWithText(TextFormField, label);

  Finder button(String label) => find.widgetWithText(FilledButton, label);

  Future<void> logIn(
    WidgetTester tester, {
    String password = FakeServer.password,
  }) async {
    await tester.enterText(field(Strings.email), ' ${FakeServer.email} ');
    await tester.enterText(field(Strings.password), password);
    await tester.tap(button(Strings.logIn));
  }

  group('login', () {
    testWidgets('opens the profile with own data', (tester) async {
      await startApp(tester);
      await logIn(tester);
      await tester.pumpAndSettle();
      await openProfile(tester);

      expect(find.text('Test Employee'), findsOneWidget);
      expect(find.text('Test Organization'), findsOneWidget);
      expect(find.text('Office'), findsOneWidget);
      expect(find.text('Astana · radius 100 m'), findsOneWidget);
      expect(find.text('Mon – Fri, 09:00 – 18:00'), findsOneWidget);
      expect(find.text('Break 60 min'), findsOneWidget);
    });

    testWidgets('empty fields are not sent', (tester) async {
      await startApp(tester);
      await tester.tap(button(Strings.logIn));
      await tester.pumpAndSettle();

      expect(find.text(Strings.enterEmail), findsOneWidget);
      expect(find.text(Strings.enterPassword), findsOneWidget);
      expect(server.requests, isEmpty);
    });

    testWidgets('wrong password shows an error and can be corrected', (
      tester,
    ) async {
      await startApp(tester);
      await logIn(tester, password: 'wrong');
      await tester.pumpAndSettle();
      expect(find.text('Wrong email or password'), findsOneWidget);

      await logIn(tester);
      await tester.pumpAndSettle();
      expect(find.text('Test Employee'), findsOneWidget);
    });

    testWidgets('missing network shows an error', (tester) async {
      server.online = false;
      await startApp(tester);
      await logIn(tester);
      await tester.pumpAndSettle();

      expect(find.textContaining('Cannot reach the server'), findsOneWidget);
    });

    testWidgets('administrator is sent to the web panel', (tester) async {
      server.role = 'ADMINISTRATOR';
      await startApp(tester);
      await logIn(tester);
      await tester.pumpAndSettle();

      expect(find.textContaining('This app is for employees'), findsOneWidget);
      expect(storage.tokens, isNull);
    });

    testWidgets('button is disabled while the request runs', (tester) async {
      server.gate = Completer();
      await startApp(tester);
      await logIn(tester);
      await tester.pump(const Duration(milliseconds: 50));

      final progress = find.descendant(
        of: find.byType(FilledButton),
        matching: find.byType(CircularProgressIndicator),
      );
      expect(progress, findsOneWidget);
      await tester.tap(find.byType(FilledButton), warnIfMissed: false);
      expect(server.count('/api/auth/login'), 1);

      server.gate!.complete();
      await tester.pumpAndSettle();
      expect(find.text('Test Employee'), findsOneWidget);
    });

    testWidgets('password can be shown', (tester) async {
      await startApp(tester);
      bool hidden() => tester
          .widget<EditableText>(
            find.descendant(
              of: field(Strings.password),
              matching: find.byType(EditableText),
            ),
          )
          .obscureText;

      expect(hidden(), isTrue);
      await tester.tap(find.byTooltip(Strings.showPassword));
      await tester.pump();
      expect(hidden(), isFalse);
    });
  });

  group('session', () {
    testWidgets('survives an app restart', (tester) async {
      storage.tokens = server.issue();
      await startApp(tester);

      expect(find.text('Test Employee'), findsOneWidget);
      expect(server.count('/api/auth/login'), 0);
    });

    testWidgets('expired access token is refreshed unnoticed', (tester) async {
      storage.tokens = server.issue();
      server.validAccess = 'expired';
      await startApp(tester);

      expect(find.text('Test Employee'), findsOneWidget);
      expect(server.count('/api/auth/refresh'), 1);
    });

    testWidgets('start without a network keeps the session', (tester) async {
      storage.tokens = server.issue();
      server.online = false;
      await startApp(tester);
      expect(find.textContaining('Cannot reach the server'), findsOneWidget);

      server.online = true;
      await tester.tap(button(Strings.retry));
      await tester.pumpAndSettle();
      expect(find.text('Test Employee'), findsOneWidget);
    });

    testWidgets('session closed by the server leads to login', (tester) async {
      storage.tokens = server.issue();
      server
        ..validAccess = null
        ..validRefresh = null;
      await startApp(tester);

      expect(find.text(Strings.sessionExpired), findsOneWidget);
      expect(button(Strings.logIn), findsOneWidget);
    });

    testWidgets('logout leads to login also after a restart', (tester) async {
      storage.tokens = server.issue();
      await startApp(tester);
      await openProfile(tester);
      await tester.tap(find.text(Strings.logOut));
      await tester.pumpAndSettle();

      expect(button(Strings.logIn), findsOneWidget);
      expect(find.text(Strings.sessionExpired), findsNothing);
      expect(server.validRefresh, isNull);
      await startApp(tester);
      expect(button(Strings.logIn), findsOneWidget);
    });
  });

  testWidgets('profile without a schedule', (tester) async {
    server.schedule = null;
    storage.tokens = server.issue();
    await startApp(tester);
    await openProfile(tester);

    expect(find.text(Strings.noSchedule), findsOneWidget);
  });

  test('working days are shortened', () {
    expect(Strings.workingDays([1, 2, 3, 4, 5]), 'Mon – Fri');
    expect(Strings.workingDays([1, 3, 5]), 'Mon, Wed, Fri');
    expect(Strings.workingDays([6, 7]), 'Sat, Sun');
    expect(Strings.workingDays([7]), 'Sun');
  });
}
