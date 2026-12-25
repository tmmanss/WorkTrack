/// Token pair issued by the server (ADR-9).
class Tokens {
  const Tokens({required this.access, required this.refresh});

  factory Tokens.fromJson(Map<String, dynamic> json) => Tokens(
    access: json['accessToken'] as String,
    refresh: json['refreshToken'] as String,
  );

  final String access;
  final String refresh;

  Map<String, dynamic> toJson() => {
    'accessToken': access,
    'refreshToken': refresh,
  };
}

class Workplace {
  const Workplace({
    required this.name,
    required this.address,
    required this.radiusMeters,
    required this.active,
  });

  factory Workplace.fromJson(Map<String, dynamic> json) => Workplace(
    name: json['name'] as String,
    address: json['address'] as String,
    radiusMeters: (json['radiusMeters'] as num).toDouble(),
    active: json['active'] as bool,
  );

  final String name;
  final String address;
  final double radiusMeters;
  final bool active;
}

/// Work schedule; days are ISO numbers (1 = Monday), times are `HH:mm`.
class WorkSchedule {
  const WorkSchedule({
    required this.workingDays,
    required this.startTime,
    required this.endTime,
    required this.breakMinutes,
  });

  factory WorkSchedule.fromJson(Map<String, dynamic> json) => WorkSchedule(
    workingDays: List.unmodifiable((json['workingDays'] as List).cast<int>()),
    startTime: json['startTime'] as String,
    endTime: json['endTime'] as String,
    breakMinutes: json['breakMinutes'] as int,
  );

  final List<int> workingDays;
  final String startTime;
  final String endTime;
  final int breakMinutes;
}

/// Own data of the signed-in user; [schedule] is null when none is assigned.
class Profile {
  const Profile({
    required this.fullName,
    required this.email,
    required this.role,
    required this.organizationName,
    required this.workplaces,
    this.schedule,
  });

  factory Profile.fromJson(
    Map<String, dynamic> json, {
    WorkSchedule? schedule,
  }) => Profile(
    fullName: json['fullName'] as String,
    email: json['email'] as String,
    role: json['role'] as String,
    organizationName:
        (json['organization'] as Map<String, dynamic>)['name'] as String,
    workplaces: List.unmodifiable(
      (json['workplaces'] as List).cast<Map<String, dynamic>>().map(
        Workplace.fromJson,
      ),
    ),
    schedule: schedule,
  );

  static const employeeRole = 'EMPLOYEE';

  final String fullName;
  final String email;
  final String role;
  final String organizationName;
  final List<Workplace> workplaces;
  final WorkSchedule? schedule;
}
