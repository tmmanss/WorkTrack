import '../data/api_exception.dart';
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
    ApiException(kind: ApiErrorKind.unreachable) =>
      'Cannot reach the server. Check your internet connection and try again.',
    _ => 'Something went wrong on the server. Please try again later.',
  };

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
