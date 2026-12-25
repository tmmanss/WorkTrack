import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../config.dart';
import '../data/auth_interceptor.dart';
import '../data/auth_repository.dart';
import '../data/models.dart';
import '../data/profile_repository.dart';
import '../data/token_storage.dart';

/// Replaced in tests to answer requests without a network.
final httpClientAdapterProvider = Provider<HttpClientAdapter>(
  (ref) => HttpClientAdapter(),
);

final tokenStorageProvider = Provider<TokenStorage>(
  (ref) => const SecureTokenStorage(),
);

Dio _createDio(Ref ref) => Dio(
  BaseOptions(
    baseUrl: AppConfig.apiBaseUrl,
    connectTimeout: const Duration(seconds: 10),
    sendTimeout: const Duration(seconds: 15),
    receiveTimeout: const Duration(seconds: 15),
  ),
)..httpClientAdapter = ref.watch(httpClientAdapterProvider);

final authRepositoryProvider = Provider<AuthRepository>((ref) {
  final repository = AuthRepository(
    _createDio(ref),
    ref.watch(tokenStorageProvider),
  );
  ref.onDispose(repository.dispose);
  return repository;
});

/// Client for protected endpoints.
final apiClientProvider = Provider<Dio>((ref) {
  final dio = _createDio(ref);
  dio.interceptors.add(AuthInterceptor(dio, ref.watch(authRepositoryProvider)));
  return dio;
});

final profileProvider = FutureProvider.autoDispose<Profile>(
  (ref) => ProfileRepository(ref.watch(apiClientProvider)).load(),
);
