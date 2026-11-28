import 'package:flutter/material.dart';

enum InstanceStatus { notInstalled, ready, updating, error }

enum InstanceCategory {
  terror,
  survival,
  tech,
  vanilla,
  pvp,
  other,
}

class GameInstance {
  final String id;
  String name;
  String version;
  String loader; // Vanilla, Fabric, Forge, Quilt, NeoForge
  InstanceStatus status;
  DateTime? lastPlayed;
  int modsCount;
  String icon;
  InstanceCategory category;
  String description;
  List<String> mods; // nomes dos mods principais (mock)

  GameInstance({
    required this.id,
    required this.name,
    required this.version,
    this.loader = 'Vanilla',
    this.status = InstanceStatus.notInstalled,
    this.lastPlayed,
    this.modsCount = 0,
    this.icon = '⛏️',
    this.category = InstanceCategory.other,
    this.description = '',
    this.mods = const [],
  });

  GameInstance copyWith({
    String? name,
    String? version,
    String? loader,
    InstanceStatus? status,
    DateTime? lastPlayed,
    int? modsCount,
    String? icon,
    InstanceCategory? category,
    String? description,
    List<String>? mods,
  }) {
    return GameInstance(
      id: id,
      name: name ?? this.name,
      version: version ?? this.version,
      loader: loader ?? this.loader,
      status: status ?? this.status,
      lastPlayed: lastPlayed ?? this.lastPlayed,
      modsCount: modsCount ?? this.modsCount,
      icon: icon ?? this.icon,
      category: category ?? this.category,
      description: description ?? this.description,
      mods: mods ?? this.mods,
    );
  }

  String get statusLabel {
    switch (status) {
      case InstanceStatus.notInstalled:
        return 'Não instalado';
      case InstanceStatus.ready:
        return 'Pronto';
      case InstanceStatus.updating:
        return 'Atualizando…';
      case InstanceStatus.error:
        return 'Erro';
    }
  }

  Color get statusColor {
    switch (status) {
      case InstanceStatus.notInstalled:
        return const Color(0xFF8B93A7);
      case InstanceStatus.ready:
        return const Color(0xFF3DDC84);
      case InstanceStatus.updating:
        return const Color(0xFFFFC857);
      case InstanceStatus.error:
        return const Color(0xFFFF3B3B);
    }
  }

  String get categoryLabel {
    switch (category) {
      case InstanceCategory.terror:
        return 'Terror';
      case InstanceCategory.survival:
        return 'Survival';
      case InstanceCategory.tech:
        return 'Tech';
      case InstanceCategory.vanilla:
        return 'Vanilla';
      case InstanceCategory.pvp:
        return 'PvP';
      case InstanceCategory.other:
        return 'Outro';
    }
  }

  Color get categoryColor {
    switch (category) {
      case InstanceCategory.terror:
        return const Color(0xFFFF3B3B);
      case InstanceCategory.survival:
        return const Color(0xFF3DDC84);
      case InstanceCategory.tech:
        return const Color(0xFF5B9CFF);
      case InstanceCategory.vanilla:
        return const Color(0xFFA8B0C0);
      case InstanceCategory.pvp:
        return const Color(0xFFFFC857);
      case InstanceCategory.other:
        return const Color(0xFF8B93A7);
    }
  }
}
