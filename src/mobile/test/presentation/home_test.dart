import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:worktrack_mobile/app.dart';
import 'package:worktrack_mobile/data/location_service.dart';
import 'package:worktrack_mobile/presentation/strings.dart';
import 'package:worktrack_mobile/state/providers.dart';

import '../fake_server.dart';

/// Check-in and check-out screen (FR-12, FR-13, FR-19, NFR-10).
void main() {
  late FakeServer server;
  late FakeLocationService location;

  setUp(() {
    server = FakeServer();
    location = FakeLocationService();
  });

  Future<void> startApp(WidgetTester tester) async {
    await tester.pumpWidget(
      ProviderScope(
        key: UniqueKey(),
        overrides: [
          httpClientAdapterProvider.overrideWithValue(server),
          tokenStorageProvider.overrideWithValue(
            MemoryTokenStorage(server.issue()),
          ),
          locationServiceProvider.overrideWithValue(location),
        ],
        child: const WorkTrackApp(),
      ),
    );
    await tester.pumpAndSettle();
  }

  Finder button(String label) => find.widgetWithText(FilledButton, label);

  Future<void> press(WidgetTester tester, Finder finder) async {
    await tester.tap(finder);
    await tester.pumpAndSettle();
  }

  Future<void> closeSheet(WidgetTester tester) async {
    await tester.tapAt(const Offset(10, 10));
    await tester.pumpAndSettle();
  }

  testWidgets('idle: location is not read before the button is pressed', (
    tester,
  ) async {
    await startApp(tester);

    expect(find.text(Strings.notCheckedIn), findsOneWidget);
    expect(find.text('00:00:00'), findsOneWidget);
    expect(find.text(Strings.noMarks), findsOneWidget);
    expect(find.text('Office'), findsOneWidget);
    expect(button('Check in'), findsOneWidget);
    expect(location.reads, 0);
  });

  testWidgets('accepted: one tap checks in, the next one checks out', (
    tester,
  ) async {
    await startApp(tester);
    await press(tester, button('Check in'));

    expect(find.textContaining('Checked in at'), findsOneWidget);
    expect(server.marks.single, {
      'requestId': isNotEmpty,
      'latitude': 51.09,
      'longitude': 71.418,
      'accuracyMeters': 10.0,
    });
    await press(tester, button(Strings.done));
    expect(find.textContaining('Working since'), findsOneWidget);

    await press(tester, button('Check out'));
    expect(find.textContaining('Checked out at'), findsOneWidget);
    await press(tester, button(Strings.done));

    expect(find.text(Strings.notCheckedIn), findsOneWidget);
    expect(server.marks[0]['requestId'], isNot(server.marks[1]['requestId']));
  });

  testWidgets('needs review: the session is open', (tester) async {
    server.markStatus = 'NEEDS_REVIEW';
    await startApp(tester);
    await press(tester, button('Check in'));

    expect(find.text('Sent for review'), findsOneWidget);
    await press(tester, button(Strings.done));
    expect(button('Check out'), findsOneWidget);
  });

  testWidgets('rejected: distance is shown, the next try is a new mark', (
    tester,
  ) async {
    server.markStatus = 'REJECTED';
    await startApp(tester);
    await press(tester, button('Check in'));

    expect(find.text('Check-in rejected'), findsOneWidget);
    expect(find.textContaining('333 m from Office'), findsOneWidget);
    await press(tester, button(Strings.done));

    server.markStatus = 'ACCEPTED';
    await press(tester, button('Check in'));
    expect(find.textContaining('Checked in at'), findsOneWidget);
    expect(server.marks[0]['requestId'], isNot(server.marks[1]['requestId']));
  });

  group('error', () {
    for (final (problem, text, hasSettings) in [
      (LocationProblem.disabled, 'is turned off on this phone', true),
      (LocationProblem.denied, 'needs your location', false),
      (LocationProblem.deniedForever, 'access is blocked', true),
      (LocationProblem.imprecise, 'approximate location', true),
      (LocationProblem.notFound, 'was not found', false),
    ]) {
      testWidgets('location ${problem.name}: can be repeated', (tester) async {
        location.problem = problem;
        await startApp(tester);
        await press(tester, button('Check in'));

        expect(find.text('Check-in not sent'), findsOneWidget);
        expect(find.textContaining(text), findsOneWidget);
        expect(server.marks, isEmpty);
        final settings = button(Strings.openSettings);
        expect(settings, hasSettings ? findsOneWidget : findsNothing);
        if (hasSettings) {
          await press(tester, settings);
          expect(location.openedSettings, [problem]);
        }

        location.problem = null;
        await press(tester, button(Strings.retry).last);
        expect(find.textContaining('Checked in at'), findsOneWidget);
      });
    }

    testWidgets('no network: repeated with the same ID and a new position', (
      tester,
    ) async {
      await startApp(tester);
      server.online = false;
      await press(tester, button('Check in'));
      expect(find.textContaining('Cannot reach the server'), findsOneWidget);
      await closeSheet(tester);
      expect(find.text('Your check-in is not confirmed yet.'), findsOneWidget);

      server.online = true;
      await press(tester, button(Strings.retry));

      expect(find.textContaining('Checked in at'), findsOneWidget);
      expect(location.reads, 2);
      expect(server.savedMarks, 1);
    });

    testWidgets('lost answer does not create a second mark', (tester) async {
      await startApp(tester);
      server.loseNextAnswer = true;
      await press(tester, button('Check in'));
      expect(find.text('Check-in not sent'), findsOneWidget);

      await press(tester, button(Strings.retry).last);

      expect(find.textContaining('Checked in at'), findsOneWidget);
      expect(server.marks[0]['requestId'], server.marks[1]['requestId']);
      expect(server.savedMarks, 1);
    });

    testWidgets('unsent mark can be cancelled', (tester) async {
      location.problem = LocationProblem.notFound;
      await startApp(tester);
      await press(tester, button('Check in'));
      await closeSheet(tester);
      await press(tester, find.text(Strings.cancel));

      expect(button('Check in'), findsOneWidget);
      expect(find.text('Your check-in is not confirmed yet.'), findsNothing);
    });

    testWidgets('conflict shows the reason and the state of the server', (
      tester,
    ) async {
      await startApp(tester);
      server
        ..refuseMarksWith = 409
        ..sessionStart = DateTime.now().toUtc();
      await press(tester, button('Check in'));

      expect(find.text('Check-in not possible'), findsOneWidget);
      expect(find.text('A work session is already open'), findsOneWidget);
      expect(find.text(Strings.retry), findsNothing);
      await press(tester, button(Strings.done));
      expect(button('Check out'), findsOneWidget);
    });

    testWidgets('deactivated account', (tester) async {
      server.refuseMarksWith = 403;
      await startApp(tester);
      await press(tester, button('Check in'));

      expect(find.textContaining('Contact your administrator'), findsOneWidget);
    });

    testWidgets('session closed by the server leads to login', (tester) async {
      await startApp(tester);
      server
        ..validAccess = null
        ..validRefresh = null;
      await press(tester, button('Check in'));

      expect(find.text(Strings.sessionExpired), findsOneWidget);
      expect(find.text('Check-in not sent'), findsNothing);
      expect(tester.takeException(), isNull);
    });
  });

  testWidgets('failed reload keeps the data and shows the error', (
    tester,
  ) async {
    await startApp(tester);
    server.online = false;
    await tester.fling(find.byType(ListView), const Offset(0, 400), 1000);
    await tester.pumpAndSettle();

    expect(find.textContaining('Cannot reach the server'), findsOneWidget);
    expect(button('Check in'), findsOneWidget);

    server.online = true;
    await press(tester, button(Strings.retry));
    expect(find.textContaining('Cannot reach the server'), findsNothing);
    expect(tester.takeException(), isNull);
  });

  testWidgets('second tap while sending is ignored', (tester) async {
    await startApp(tester);
    final gate = server.gate = Completer();
    await tester.tap(button('Check in'));
    await tester.pump(const Duration(milliseconds: 50));
    expect(find.text(Strings.sending), findsOneWidget);
    await tester.tap(find.byType(FilledButton), warnIfMissed: false);
    gate.complete();
    await tester.pumpAndSettle();

    expect(server.marks, hasLength(1));
  });

  testWidgets('open session is shown after a restart with a running timer', (
    tester,
  ) async {
    server.sessionStart = DateTime.now().toUtc().subtract(
      const Duration(hours: 2, minutes: 5, seconds: 30),
    );
    await startApp(tester);

    expect(button('Check out'), findsOneWidget);
    expect(find.textContaining('02:05:3'), findsOneWidget);
  });

  testWidgets('today lists marks in order with worked time and lateness', (
    tester,
  ) async {
    server.day = {
      'date': '2026-12-25',
      'workedMinutes': 219,
      'lateMinutes': 21,
      'sessions': [
        {
          'checkedInAt': '2026-12-25T04:21:00Z',
          'startedAt': '2026-12-25T04:21:00Z',
          'endedAt': '2026-12-25T08:00:00Z',
          'workplaceName': 'Office',
          'checkInStatus': 'NEEDS_REVIEW',
          'checkOutStatus': 'ACCEPTED',
        },
      ],
      'rejectedAttempts': [
        {
          'type': 'CHECK_IN',
          'recordedAt': '2026-12-25T04:15:00Z',
          'workplaceName': 'Office',
          'distanceMeters': 300.0,
        },
      ],
    };
    await startApp(tester);

    expect(find.text('3h 39m'), findsOneWidget);
    expect(find.text('Late 21 min'), findsOneWidget);
    final rejected = tester.getTopLeft(find.text('Rejected')).dy;
    final review = tester.getTopLeft(find.text('Needs review')).dy;
    final accepted = tester.getTopLeft(find.text('Accepted')).dy;
    expect(rejected < review && review < accepted, isTrue);
  });

  testWidgets('check-in rejected by the administrator: no check-out is shown', (
    tester,
  ) async {
    server.day = {
      'date': '2026-12-25',
      'workedMinutes': 0,
      'lateMinutes': 0,
      'sessions': [
        {
          'checkedInAt': '2026-12-25T04:00:00Z',
          'startedAt': '2026-12-25T04:00:00Z',
          'endedAt': '2026-12-25T04:30:00Z',
          'workplaceName': 'Office',
          'checkInStatus': 'REJECTED',
          'checkOutStatus': null,
          'counted': false,
        },
      ],
      'rejectedAttempts': <Object>[],
    };
    await startApp(tester);

    expect(find.text('Rejected'), findsOneWidget);
    expect(find.text('Check out'), findsNothing);
    expect(button('Check in'), findsOneWidget);
  });
}
