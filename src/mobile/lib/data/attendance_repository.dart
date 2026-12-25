import 'dart:async';
import 'dart:io';

import 'package:dio/dio.dart';

import 'api_exception.dart';
import 'attendance_models.dart';
import 'location_service.dart';

/// Check-in, check-out and the state of the day (FR-12, FR-13, FR-26).
class AttendanceRepository {
  const AttendanceRepository(this._dio);

  final Dio _dio;

  /// Sending the same [requestId] again returns the saved result (FR-17).
  Future<Mark> mark(
    MarkType type,
    String requestId,
    DeviceLocation location,
  ) async {
    final path = switch (type) {
      MarkType.checkIn => '/api/attendance/check-in',
      MarkType.checkOut => '/api/attendance/check-out',
    };
    try {
      final response = await _dio.post<Map<String, dynamic>>(
        path,
        data: {
          'requestId': requestId,
          'latitude': location.latitude,
          'longitude': location.longitude,
          'accuracyMeters': location.accuracyMeters,
        },
      );
      return Mark.fromJson(response.data!);
    } on DioException catch (error) {
      throw ApiException.from(error);
    }
  }

  Future<TodayAttendance> today() async {
    try {
      final (current, history) = await (
        _dio.get<Map<String, dynamic>>('/api/attendance/current'),
        _dio.get<Map<String, dynamic>>('/api/attendance/history'),
      ).wait;
      return TodayAttendance.fromJson(
        current.data!,
        history.data!,
        clockOffset: _clockOffset(current.headers),
      );
    } on ParallelWaitError<dynamic, (AsyncError?, AsyncError?)> catch (error) {
      final cause = (error.errors.$1 ?? error.errors.$2)!.error;
      throw cause is DioException ? ApiException.from(cause) : cause;
    }
  }

  static Duration _clockOffset(Headers headers) {
    final date = headers.value(HttpHeaders.dateHeader);
    if (date == null) {
      return Duration.zero;
    }
    try {
      return HttpDate.parse(date).difference(DateTime.now());
    } on HttpException {
      return Duration.zero;
    }
  }
}
