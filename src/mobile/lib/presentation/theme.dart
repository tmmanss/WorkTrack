import 'package:flutter/material.dart';

import '../data/attendance_models.dart';

/// Colours and shapes of the prototype (docs/prototype/mobile.html).
abstract final class AppTheme {
  static const _primary = Color(0xFF2457D6);
  static const _primaryContainer = Color(0xFFE3EBFF);
  static const _background = Color(0xFFF6F8FC);
  static const _text = Color(0xFF1B2430);
  static const _mutedText = Color(0xFF5B6676);
  static const _border = Color(0xFFE3E8F0);
  static const _error = Color(0xFFDC2626);

  static ThemeData light() {
    final colors = ColorScheme.fromSeed(seedColor: _primary).copyWith(
      primary: _primary,
      primaryContainer: _primaryContainer,
      onPrimaryContainer: _primary,
      surface: _background,
      onSurface: _text,
      onSurfaceVariant: _mutedText,
      outlineVariant: _border,
      error: _error,
    );
    const buttonSize = Size.fromHeight(52);
    final inputBorder = OutlineInputBorder(
      borderRadius: BorderRadius.circular(12),
      borderSide: const BorderSide(color: _border),
    );
    return ThemeData(
      colorScheme: colors,
      scaffoldBackgroundColor: _background,
      cardTheme: CardThemeData(
        color: Colors.white,
        elevation: 1,
        margin: EdgeInsets.zero,
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
      ),
      inputDecorationTheme: InputDecorationTheme(
        filled: true,
        fillColor: Colors.white,
        border: inputBorder,
        enabledBorder: inputBorder,
      ),
      filledButtonTheme: FilledButtonThemeData(
        style: FilledButton.styleFrom(minimumSize: buttonSize),
      ),
    );
  }
}

/// Icon and colours of a mark status or a problem.
class StatusLook {
  const StatusLook._(this.icon, this.color, this.background);

  factory StatusLook.of(MarkStatus status) => switch (status) {
    MarkStatus.accepted => const StatusLook._(
      Icons.check,
      Color(0xFF15803D),
      Color(0xFFE7F6EC),
    ),
    MarkStatus.needsReview => const StatusLook._(
      Icons.warning_amber,
      Color(0xFFB45309),
      Color(0xFFFEF3C7),
    ),
    MarkStatus.rejected => const StatusLook._(
      Icons.close,
      Color(0xFFDC2626),
      Color(0xFFFDECEC),
    ),
  };

  factory StatusLook.problem([IconData? icon]) => StatusLook._(
    icon ?? Icons.cloud_off_outlined,
    const Color(0xFF64748B),
    const Color(0xFFEEF1F5),
  );

  final IconData icon;
  final Color color;
  final Color background;
}
