enum MarkType {
  checkIn('CHECK_IN'),
  checkOut('CHECK_OUT');

  const MarkType(this.code);

  factory MarkType.fromCode(String code) =>
      values.firstWhere((type) => type.code == code);

  final String code;
}

/// Decision of the server about a mark (FR-15).
enum MarkStatus {
  accepted('ACCEPTED'),
  rejected('REJECTED'),
  needsReview('NEEDS_REVIEW');

  const MarkStatus(this.code);

  factory MarkStatus.fromCode(String code) =>
      values.firstWhere((status) => status.code == code);

  final String code;
}

/// Saved check-in or check-out with the server time.
class Mark {
  const Mark({
    required this.type,
    required this.status,
    required this.time,
    required this.workplaceName,
    this.distanceMeters,
  });

  factory Mark.fromJson(Map<String, dynamic> json) => Mark(
    type: MarkType.fromCode(json['type'] as String),
    status: MarkStatus.fromCode(json['status'] as String),
    time: DateTime.parse(json['recordedAt'] as String),
    workplaceName: json['workplaceName'] as String,
    distanceMeters: (json['distanceMeters'] as num).toDouble(),
  );

  final MarkType type;
  final MarkStatus status;
  final DateTime time;
  final String workplaceName;
  final double? distanceMeters;
}

class OpenSession {
  const OpenSession({required this.startedAt, required this.workplaceName});

  factory OpenSession.fromJson(Map<String, dynamic> json) => OpenSession(
    startedAt: DateTime.parse(json['startedAt'] as String),
    workplaceName: json['workplaceName'] as String,
  );

  final DateTime startedAt;
  final String workplaceName;
}

/// State of the current day; all values are calculated by the server.
class TodayAttendance {
  const TodayAttendance({
    required this.clockOffset,
    this.session,
    this.workedMinutes = 0,
    this.lateMinutes = 0,
    this.marks = const [],
  });

  /// [current] is the answer of `/current`, [history] of `/history`.
  factory TodayAttendance.fromJson(
    Map<String, dynamic> current,
    Map<String, dynamic> history, {
    required Duration clockOffset,
  }) {
    final session = current['session'] as Map<String, dynamic>?;
    final today = (history['days'] as List)
        .cast<Map<String, dynamic>>()
        .where((day) => day['date'] == history['to'])
        .firstOrNull;
    return TodayAttendance(
      clockOffset: clockOffset,
      session: session == null ? null : OpenSession.fromJson(session),
      workedMinutes: today?['workedMinutes'] as int? ?? 0,
      lateMinutes: today?['lateMinutes'] as int? ?? 0,
      marks: today == null ? const [] : List.unmodifiable(_marks(today)),
    );
  }

  static List<Mark> _marks(Map<String, dynamic> day) {
    final marks = [
      for (final session
          in (day['sessions'] as List).cast<Map<String, dynamic>>()) ...[
        Mark(
          type: MarkType.checkIn,
          status: MarkStatus.fromCode(session['checkInStatus'] as String),
          time: DateTime.parse(session['checkedInAt'] as String),
          workplaceName: session['workplaceName'] as String,
        ),
        // A session closed by an administrator has an end without a check-out (ADR-19).
        if (session['checkOutStatus'] case final String status)
          Mark(
            type: MarkType.checkOut,
            status: MarkStatus.fromCode(status),
            time: DateTime.parse(session['endedAt'] as String),
            workplaceName: session['workplaceName'] as String,
          ),
      ],
      for (final attempt
          in (day['rejectedAttempts'] as List).cast<Map<String, dynamic>>())
        Mark(
          type: MarkType.fromCode(attempt['type'] as String),
          status: MarkStatus.rejected,
          time: DateTime.parse(attempt['recordedAt'] as String),
          workplaceName: attempt['workplaceName'] as String,
          distanceMeters: (attempt['distanceMeters'] as num).toDouble(),
        ),
    ];
    return marks..sort((a, b) => a.time.compareTo(b.time));
  }

  /// Server clock minus device clock, so a wrong device time does not spoil the timer (FR-16).
  final Duration clockOffset;
  final OpenSession? session;

  /// Closed sessions of the day without the break.
  final int workedMinutes;
  final int lateMinutes;
  final List<Mark> marks;
}
