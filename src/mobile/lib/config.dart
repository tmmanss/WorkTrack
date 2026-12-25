/// Build-time settings, passed with `--dart-define`.
abstract final class AppConfig {
  /// The default is the development machine as seen from the Android emulator.
  static const apiBaseUrl = String.fromEnvironment(
    'API_BASE_URL',
    defaultValue: 'http://10.0.2.2:8080',
  );
}
