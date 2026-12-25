import 'package:flutter/material.dart';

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
