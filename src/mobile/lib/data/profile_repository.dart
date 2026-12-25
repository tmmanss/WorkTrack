import 'dart:async';

import 'package:dio/dio.dart';

import 'api_exception.dart';
import 'models.dart';

/// Own profile and schedule (FR-05, FR-11).
class ProfileRepository {
  const ProfileRepository(this._dio);

  final Dio _dio;

  Future<Profile> load() async {
    try {
      final (profile, schedule) = await (
        _dio.get<Map<String, dynamic>>('/api/me'),
        _schedule(),
      ).wait;
      return Profile.fromJson(profile.data!, schedule: schedule);
    } on ParallelWaitError<dynamic, (AsyncError?, AsyncError?)> catch (error) {
      final cause = (error.errors.$1 ?? error.errors.$2)!.error;
      throw cause is DioException ? ApiException.from(cause) : cause;
    }
  }

  /// 404 means that no schedule is assigned.
  Future<WorkSchedule?> _schedule() async {
    try {
      final response = await _dio.get<Map<String, dynamic>>('/api/me/schedule');
      return WorkSchedule.fromJson(response.data!);
    } on DioException catch (error) {
      if (error.response?.statusCode == 404) {
        return null;
      }
      rethrow;
    }
  }
}
