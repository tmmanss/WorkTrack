import 'dart:convert';

import 'package:flutter/services.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';

import 'models.dart';

abstract interface class TokenStorage {
  Future<Tokens?> read();

  Future<void> write(Tokens tokens);

  Future<void> clear();
}

/// Keeps both tokens in one encrypted entry, so they are always replaced together.
class SecureTokenStorage implements TokenStorage {
  const SecureTokenStorage([this._storage = const FlutterSecureStorage()]);

  static const _key = 'tokens';

  final FlutterSecureStorage _storage;

  /// Unreadable data (for example a lost encryption key) means that the user has to log in again.
  @override
  Future<Tokens?> read() async {
    try {
      final value = await _storage.read(key: _key);
      return value == null
          ? null
          : Tokens.fromJson(jsonDecode(value) as Map<String, dynamic>);
    } on PlatformException {
      await _storage.deleteAll();
    } on FormatException {
      await clear();
    }
    return null;
  }

  @override
  Future<void> write(Tokens tokens) =>
      _storage.write(key: _key, value: jsonEncode(tokens.toJson()));

  @override
  Future<void> clear() => _storage.delete(key: _key);
}
