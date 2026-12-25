import 'dart:async';

import 'package:geolocator/geolocator.dart';

/// One reading of the device position; [accuracyMeters] is 0 when the device does not know it.
class DeviceLocation {
  const DeviceLocation({
    required this.latitude,
    required this.longitude,
    required this.accuracyMeters,
  });

  final double latitude;
  final double longitude;
  final double accuracyMeters;
}

enum LocationProblem {
  /// Location is switched off for the whole device, or the user declined the system dialog that
  /// turns on Location Accuracy.
  disabled,

  /// Refused now, the system can ask again.
  denied,

  /// Refused permanently, only the app settings can change it.
  deniedForever,

  /// Only the approximate location is allowed.
  imprecise,

  /// No position within the time limit.
  notFound,
}

class LocationException implements Exception {
  const LocationException(this.problem);

  final LocationProblem problem;

  @override
  String toString() => 'LocationException(${problem.name})';
}

/// Reads the position only on request, never in the background (NFR-05).
abstract interface class LocationService {
  /// Asks for the permission if needed; throws [LocationException].
  Future<DeviceLocation> read();

  /// Opens the settings page where [problem] can be solved.
  Future<void> openSettings(LocationProblem problem);
}

class GeolocatorLocationService implements LocationService {
  const GeolocatorLocationService();

  static const _timeLimit = Duration(seconds: 20);

  @override
  Future<DeviceLocation> read() async {
    if (!await Geolocator.isLocationServiceEnabled()) {
      throw const LocationException(LocationProblem.disabled);
    }
    await _checkPermission();
    try {
      final position = await Geolocator.getCurrentPosition(
        locationSettings: AndroidSettings(
          accuracy: LocationAccuracy.high,
          timeLimit: _timeLimit,
        ),
      );
      return DeviceLocation(
        latitude: position.latitude,
        longitude: position.longitude,
        accuracyMeters: position.accuracy,
      );
    } on TimeoutException {
      throw const LocationException(LocationProblem.notFound);
    } on LocationServiceDisabledException {
      throw const LocationException(LocationProblem.disabled);
    }
  }

  Future<void> _checkPermission() async {
    var permission = await Geolocator.checkPermission();
    if (permission == LocationPermission.denied) {
      permission = await Geolocator.requestPermission();
    }
    if (permission == LocationPermission.denied) {
      throw const LocationException(LocationProblem.denied);
    }
    if (permission == LocationPermission.deniedForever) {
      throw const LocationException(LocationProblem.deniedForever);
    }
    if (await Geolocator.getLocationAccuracy() ==
        LocationAccuracyStatus.reduced) {
      throw const LocationException(LocationProblem.imprecise);
    }
  }

  @override
  Future<void> openSettings(LocationProblem problem) =>
      problem == LocationProblem.disabled
      ? Geolocator.openLocationSettings()
      : Geolocator.openAppSettings();
}
