import '../data/api_exception.dart';
import '../data/attendance_models.dart';
import '../data/location_service.dart';
import '../data/models.dart';

/// All texts of the app in one place (ADR-17).
abstract final class Strings {
  static const appName = 'WorkTrack';
  static const appSubtitle = 'Attendance and working time';

  static const email = 'Email';
  static const password = 'Password';
  static const showPassword = 'Show password';
  static const hidePassword = 'Hide password';
  static const logIn = 'Log in';
  static const enterEmail = 'Enter your email';
  static const enterPassword = 'Enter your password';
  static const sessionExpired = 'Your session has ended. Please log in again.';

  static const home = 'Home';
  static const notCheckedIn = 'Not checked in';
  static const locating = 'Finding your location…';
  static const sending = 'Sending…';
  static const today = 'Today';
  static const noMarks = 'No marks yet. Tap “Check in” to start your day.';
  static const done = 'Done';
  static const cancel = 'Cancel';
  static const openSettings = 'Open settings';

  static const profile = 'Profile';
  static const organization = 'Organization';
  static const workplaces = 'Assigned workplaces';
  static const noWorkplaces = 'No workplace is assigned';
  static const schedule = 'Schedule';
  static const noSchedule = 'No schedule is assigned';
  static const noBreak = 'No break';
  static const logOut = 'Log out';
  static const retry = 'Try again';

  static const _days = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];

  static String error(Object error) => switch (error) {
    ApiException(kind: ApiErrorKind.invalidCredentials) =>
      'Wrong email or password',
    ApiException(kind: ApiErrorKind.sessionExpired) => sessionExpired,
    ApiException(kind: ApiErrorKind.notEmployee) =>
      'This app is for employees. Administrators use the web panel.',
    ApiException(kind: ApiErrorKind.conflict, :final message) =>
      message ?? 'This is not possible right now.',
    ApiException(kind: ApiErrorKind.forbidden) =>
      'Your account cannot do this. Contact your administrator.',
    LocationException(:final problem) => _locationProblem(problem),
    ApiException(kind: ApiErrorKind.unreachable) =>
      'Cannot reach the server. Check your internet connection and try again.',
    _ => 'Something went wrong on the server. Please try again later.',
  };

  static String _locationProblem(LocationProblem problem) => switch (problem) {
    LocationProblem.disabled =>
      'Location or Location Accuracy is turned off on this phone. Turn it on, then try again.',
    LocationProblem.denied =>
      'WorkTrack needs your location to confirm that you are at work. '
          'It is read only when you check in or out.',
    LocationProblem.deniedForever =>
      'Location access is blocked. Allow it for WorkTrack in the settings, then try again.',
    LocationProblem.imprecise =>
      'Only an approximate location is allowed. '
          'Turn on the precise location for WorkTrack in the settings, then try again.',
    LocationProblem.notFound =>
      'Your location was not found. Move closer to a window or go outside, then try again.',
  };

  static String markType(MarkType type) => switch (type) {
    MarkType.checkIn => 'Check in',
    MarkType.checkOut => 'Check out',
  };

  static String _noun(MarkType type) => switch (type) {
    MarkType.checkIn => 'Check-in',
    MarkType.checkOut => 'Check-out',
  };

  static String markStatus(MarkStatus status) => switch (status) {
    MarkStatus.accepted => 'Accepted',
    MarkStatus.needsReview => 'Needs review',
    MarkStatus.rejected => 'Rejected',
  };

  static String markNotSent(MarkType type) => '${_noun(type)} not sent';

  static String markRefused(MarkType type) => '${_noun(type)} not possible';

  /// The server may have saved the mark although its answer was lost, so nothing is promised.
  static String notSent(MarkType type) =>
      'Your ${_noun(type).toLowerCase()} is not confirmed yet.';

  static String resultTitle(Mark mark) => switch (mark.status) {
    MarkStatus.accepted => switch (mark.type) {
      MarkType.checkIn => 'Checked in at ${time(mark.time)}',
      MarkType.checkOut => 'Checked out at ${time(mark.time)}',
    },
    MarkStatus.needsReview => 'Sent for review',
    MarkStatus.rejected => '${_noun(mark.type)} rejected',
  };

  static String resultText(Mark mark) => switch (mark.status) {
    MarkStatus.accepted => mark.workplaceName,
    MarkStatus.needsReview =>
      'Your location could not be confirmed precisely. '
          'Your administrator will review it. Your time is recorded.',
    MarkStatus.rejected =>
      'You are ${distance(mark.distanceMeters ?? 0)} from ${mark.workplaceName}, '
          'outside the work zone. Move closer and try again.',
  };

  static String distance(double meters) => meters < 1000
      ? '${meters.round()} m'
      : '${(meters / 1000).toStringAsFixed(1)} km';

  static String workingSince(DateTime start) {
    final local = start.toLocal();
    final now = DateTime.now();
    final sameDay =
        local.year == now.year &&
        local.month == now.month &&
        local.day == now.day;
    final day = sameDay
        ? ''
        : '${_two(local.day)}.${_two(local.month)}.${local.year}, ';
    return 'Working since $day${time(start)}';
  }

  static String worked(int minutes) => '${minutes ~/ 60}h ${minutes % 60}m';

  static String late(int minutes) => 'Late $minutes min';

  static String timer(Duration elapsed) =>
      '${_two(elapsed.inHours)}:${_two(elapsed.inMinutes % 60)}:${_two(elapsed.inSeconds % 60)}';

  /// Local time of the phone.
  static String time(DateTime time) {
    final local = time.toLocal();
    return '${_two(local.hour)}:${_two(local.minute)}';
  }

  static String _two(int value) => value.toString().padLeft(2, '0');

  static String workplaceDetails(Workplace workplace) =>
      '${workplace.address} · radius ${workplace.radiusMeters.round()} m'
      '${workplace.active ? '' : ' · inactive'}';

  static String shift(WorkSchedule schedule) =>
      '${workingDays(schedule.workingDays)}, ${schedule.startTime} – ${schedule.endTime}';

  static String breakLength(WorkSchedule schedule) => schedule.breakMinutes == 0
      ? noBreak
      : 'Break ${schedule.breakMinutes} min';

  /// Three or more days in a row become a range: `Mon – Fri`, otherwise `Mon, Wed`.
  static String workingDays(List<int> days) {
    final inRow = days.length > 2 && days.last - days.first == days.length - 1;
    return inRow
        ? '${_days[days.first - 1]} – ${_days[days.last - 1]}'
        : days.map((day) => _days[day - 1]).join(', ');
  }
}
