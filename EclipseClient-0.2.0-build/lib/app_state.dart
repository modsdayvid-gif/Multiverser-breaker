import 'package:flutter/foundation.dart';
import 'models/account.dart';
import 'models/instance.dart';

class AppState extends ChangeNotifier {
  int currentPage = 0;
  String selectedInstanceId = 'terror-1201';

  // Settings
  bool showExperimental = false;
  int allocatedRamMb = 6144;
  String javaPath = 'Automático';
  bool closeAfterLaunch = false;
  bool keepLauncherOpen = true;

  final List<GameInstance> instances = [
    // ===== TERROR (prioridade) =====
    GameInstance(
      id: 'terror-1201',
      name: 'Eclipse Terror',
      version: '1.20.1',
      loader: 'Forge',
      status: InstanceStatus.ready,
      lastPlayed: DateTime.now().subtract(const Duration(hours: 5)),
      modsCount: 38,
      icon: '🩸',
      category: InstanceCategory.terror,
      description:
          'Pacote completo de terror para 1.20.1. Inclui From the Fog, Cave Dweller, The Man from the Fog e mais.',
      mods: [
        'From the Fog',
        'The Man from the Fog',
        'Cave Dweller Reimagined',
        'The Obsessed',
        'Mutant Monsters',
        'Spooky Doors',
        'Verity Dweller',
        'Server-Side Horror',
        'Sound Physics Remastered',
        'AmbientSounds',
      ],
    ),
    GameInstance(
      id: 'terror-hardcore',
      name: 'Terror Hardcore',
      version: '1.20.1',
      loader: 'Forge',
      status: InstanceStatus.notInstalled,
      modsCount: 52,
      icon: '😱',
      category: InstanceCategory.terror,
      description:
          'Versão mais pesada e assustadora. Adiciona Born in Chaos, Deeper and Darker e estruturas horripilantes.',
      mods: [
        'From the Fog',
        'Cave Dweller Reimagined',
        'Born in Chaos',
        'Deeper and Darker',
        'The Obsessed',
        'When Dungeons Arise',
        'YUNG\'s Better Dungeons',
        'Mutant Monsters',
      ],
    ),
    GameInstance(
      id: 'terror-fabric',
      name: 'Terror Fabric (Leve)',
      version: '1.20.1',
      loader: 'Fabric',
      status: InstanceStatus.notInstalled,
      modsCount: 22,
      icon: '🌑',
      category: InstanceCategory.terror,
      description: 'Alternativa mais leve em Fabric com os principais mods de horror compatíveis.',
      mods: [
        'From the Fog',
        'Cave Dweller',
        'Sodium',
        'Iris',
        'Sound Physics Remastered',
      ],
    ),

    // ===== OUTROS =====
    GameInstance(
      id: 'default',
      name: 'Vanilla Atual',
      version: '1.21.4',
      loader: 'Vanilla',
      status: InstanceStatus.notInstalled,
      icon: '🌍',
      category: InstanceCategory.vanilla,
      description: 'Minecraft puro, sem mods.',
    ),
    GameInstance(
      id: 'fabric-survival',
      name: 'Fabric Survival',
      version: '1.21.3',
      loader: 'Fabric',
      status: InstanceStatus.ready,
      lastPlayed: DateTime.now().subtract(const Duration(days: 3)),
      modsCount: 47,
      icon: '🧵',
      category: InstanceCategory.survival,
      description: 'Survival otimizado com performance e qualidade de vida.',
      mods: ['Sodium', 'Lithium', 'Iris', 'Mod Menu', 'Roughly Enough Items'],
    ),
    GameInstance(
      id: 'forge-tech',
      name: 'Tech & Magic',
      version: '1.20.1',
      loader: 'Forge',
      status: InstanceStatus.ready,
      lastPlayed: DateTime.now().subtract(const Duration(days: 8)),
      modsCount: 112,
      icon: '⚙️',
      category: InstanceCategory.tech,
      description: 'Create, Mekanism, Applied Energistics e magia.',
      mods: ['Create', 'Mekanism', 'Applied Energistics 2', 'Botania'],
    ),
  ];

  final List<Account> accounts = [
    Account(id: 'offline-1', name: 'Player', type: AccountType.offline, isActive: true),
  ];

  final List<String> availableVersions = [
    '1.21.4',
    '1.21.3',
    '1.21.1',
    '1.20.6',
    '1.20.1',
    '1.19.4',
    '1.18.2',
    '1.16.5',
    '1.12.2',
    '1.8.9',
  ];

  final List<String> loaders = ['Vanilla', 'Fabric', 'Forge', 'Quilt', 'NeoForge'];

  // Filtro rápido por categoria
  List<GameInstance> get terrorInstances =>
      instances.where((i) => i.category == InstanceCategory.terror).toList();

  GameInstance get selectedInstance {
    return instances.firstWhere(
      (i) => i.id == selectedInstanceId,
      orElse: () => instances.first,
    );
  }

  Account get activeAccount {
    return accounts.firstWhere((a) => a.isActive, orElse: () => accounts.first);
  }

  void setPage(int page) {
    currentPage = page;
    notifyListeners();
  }

  void selectInstance(String id) {
    selectedInstanceId = id;
    notifyListeners();
  }

  void addInstance(GameInstance instance) {
    instances.add(instance);
    selectedInstanceId = instance.id;
    notifyListeners();
  }

  void updateInstance(GameInstance updated) {
    final idx = instances.indexWhere((i) => i.id == updated.id);
    if (idx >= 0) {
      instances[idx] = updated;
      notifyListeners();
    }
  }

  void removeInstance(String id) {
    if (instances.length <= 1) return;
    instances.removeWhere((i) => i.id == id);
    if (selectedInstanceId == id) {
      selectedInstanceId = instances.first.id;
    }
    notifyListeners();
  }

  void setActiveAccount(String id) {
    for (final a in accounts) {
      a.isActive = a.id == id;
    }
    notifyListeners();
  }

  void addAccount(Account account) {
    for (final a in accounts) {
      a.isActive = false;
    }
    account.isActive = true;
    accounts.add(account);
    notifyListeners();
  }

  void updateOfflineName(String name) {
    final offline = accounts.where((a) => a.type == AccountType.offline);
    if (offline.isNotEmpty) {
      offline.first.name = name.trim().isEmpty ? 'Player' : name.trim();
      notifyListeners();
    }
  }

  void setShowExperimental(bool value) {
    showExperimental = value;
    notifyListeners();
  }

  void setAllocatedRam(int mb) {
    allocatedRamMb = mb;
    notifyListeners();
  }

  void setCloseAfterLaunch(bool value) {
    closeAfterLaunch = value;
    notifyListeners();
  }

  void setKeepLauncherOpen(bool value) {
    keepLauncherOpen = value;
    notifyListeners();
  }

  void simulatePlay() {
    final inst = selectedInstance;
    if (inst.status == InstanceStatus.notInstalled) {
      updateInstance(inst.copyWith(status: InstanceStatus.updating));
      Future.delayed(const Duration(seconds: 2), () {
        updateInstance(inst.copyWith(
          status: InstanceStatus.ready,
          lastPlayed: DateTime.now(),
        ));
      });
    } else {
      updateInstance(inst.copyWith(lastPlayed: DateTime.now()));
    }
  }
}
