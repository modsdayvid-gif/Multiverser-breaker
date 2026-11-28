import 'package:flutter/material.dart';
import 'package:intl/intl.dart';
import 'package:provider/provider.dart';
import '../app_state.dart';
import '../models/instance.dart';
import '../theme/app_theme.dart';

class InstancesScreen extends StatelessWidget {
  const InstancesScreen({super.key});

  @override
  Widget build(BuildContext context) {
    final state = context.watch<AppState>();

    return ListView(
      padding: const EdgeInsets.fromLTRB(20, 16, 20, 32),
      children: [
        Row(
          children: [
            const Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    'Instâncias',
                    style: TextStyle(fontSize: 24, fontWeight: FontWeight.w900),
                  ),
                  SizedBox(height: 4),
                  Text(
                    'Cada instância tem versão, loader e mods independentes.',
                    style: TextStyle(color: AppColors.muted, fontSize: 13),
                  ),
                ],
              ),
            ),
            FilledButton.icon(
              onPressed: () => _showCreateDialog(context),
              icon: const Icon(Icons.add, size: 18),
              label: const Text('Nova'),
            ),
          ],
        ),
        const SizedBox(height: 20),
        ...state.instances.map((inst) => Padding(
              padding: const EdgeInsets.only(bottom: 12),
              child: _InstanceTile(
                instance: inst,
                selected: inst.id == state.selectedInstanceId,
                onSelect: () => state.selectInstance(inst.id),
                onDelete: state.instances.length > 1
                    ? () {
                        state.removeInstance(inst.id);
                        ScaffoldMessenger.of(context).showSnackBar(
                          SnackBar(content: Text('${inst.name} removida')),
                        );
                      }
                    : null,
              ),
            )),
      ],
    );
  }

  void _showCreateDialog(BuildContext context) {
    final nameCtrl = TextEditingController(text: 'Nova instância');
    String version = context.read<AppState>().availableVersions.first;
    String loader = 'Vanilla';
    String icon = '⛏️';

    showDialog(
      context: context,
      builder: (ctx) => StatefulBuilder(
        builder: (ctx, setLocal) {
          return AlertDialog(
            backgroundColor: AppColors.surfaceElevated,
            shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(18)),
            title: const Text('Nova instância', style: TextStyle(fontWeight: FontWeight.w800)),
            content: SizedBox(
              width: 360,
              child: Column(
                mainAxisSize: MainAxisSize.min,
                children: [
                  TextField(
                    controller: nameCtrl,
                    decoration: const InputDecoration(
                      labelText: 'Nome',
                      prefixIcon: Icon(Icons.label_outline),
                    ),
                  ),
                  const SizedBox(height: 14),
                  DropdownButtonFormField<String>(
                    value: version,
                    dropdownColor: AppColors.surfaceElevated,
                    decoration: const InputDecoration(labelText: 'Versão do Minecraft'),
                    items: context
                        .read<AppState>()
                        .availableVersions
                        .map((v) => DropdownMenuItem(value: v, child: Text(v)))
                        .toList(),
                    onChanged: (v) => setLocal(() => version = v ?? version),
                  ),
                  const SizedBox(height: 14),
                  DropdownButtonFormField<String>(
                    value: loader,
                    dropdownColor: AppColors.surfaceElevated,
                    decoration: const InputDecoration(labelText: 'Loader'),
                    items: context
                        .read<AppState>()
                        .loaders
                        .map((l) => DropdownMenuItem(value: l, child: Text(l)))
                        .toList(),
                    onChanged: (v) => setLocal(() => loader = v ?? loader),
                  ),
                  const SizedBox(height: 14),
                  DropdownButtonFormField<String>(
                    value: icon,
                    dropdownColor: AppColors.surfaceElevated,
                    decoration: const InputDecoration(labelText: 'Ícone'),
                    items: const ['🩸', '😱', '🌑', '⛏️', '🌍', '🧵', '⚙️', '🔥', '💎', '🐉', '🏰']
                        .map((e) => DropdownMenuItem(value: e, child: Text(e, style: const TextStyle(fontSize: 20))))
                        .toList(),
                    onChanged: (v) => setLocal(() => icon = v ?? icon),
                  ),
                ],
              ),
            ),
            actions: [
              TextButton(
                onPressed: () => Navigator.pop(ctx),
                child: const Text('Cancelar'),
              ),
              FilledButton(
                onPressed: () {
                  final state = context.read<AppState>();
                  final id = 'inst-${DateTime.now().millisecondsSinceEpoch}';
                  state.addInstance(GameInstance(
                    id: id,
                    name: nameCtrl.text.trim().isEmpty ? 'Nova instância' : nameCtrl.text.trim(),
                    version: version,
                    loader: loader,
                    icon: icon,
                    status: InstanceStatus.notInstalled,
                  ));
                  Navigator.pop(ctx);
                  ScaffoldMessenger.of(context).showSnackBar(
                    const SnackBar(content: Text('Instância criada (mock)')),
                  );
                },
                child: const Text('Criar'),
              ),
            ],
          );
        },
      ),
    );
  }
}

class _InstanceTile extends StatelessWidget {
  final GameInstance instance;
  final bool selected;
  final VoidCallback onSelect;
  final VoidCallback? onDelete;

  const _InstanceTile({
    required this.instance,
    required this.selected,
    required this.onSelect,
    this.onDelete,
  });

  @override
  Widget build(BuildContext context) {
    return Material(
      color: Colors.transparent,
      child: InkWell(
        onTap: onSelect,
        borderRadius: BorderRadius.circular(16),
        child: AnimatedContainer(
          duration: const Duration(milliseconds: 160),
          padding: const EdgeInsets.all(14),
          decoration: BoxDecoration(
            color: selected ? AppColors.accent.withOpacity(0.08) : AppColors.panel,
            borderRadius: BorderRadius.circular(16),
            border: Border.all(
              color: selected ? AppColors.accent.withOpacity(0.45) : AppColors.border,
              width: selected ? 1.5 : 1,
            ),
          ),
          child: Row(
            children: [
              Container(
                width: 52,
                height: 52,
                decoration: BoxDecoration(
                  color: AppColors.surfaceElevated,
                  borderRadius: BorderRadius.circular(14),
                  border: Border.all(color: AppColors.border),
                ),
                child: Center(child: Text(instance.icon, style: const TextStyle(fontSize: 26))),
              ),
              const SizedBox(width: 14),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Row(
                      children: [
                        Text(
                          instance.name,
                          style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 15),
                        ),
                        const SizedBox(width: 8),
                        Container(
                          padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 2),
                          decoration: BoxDecoration(
                            color: instance.categoryColor.withOpacity(0.15),
                            borderRadius: BorderRadius.circular(6),
                          ),
                          child: Text(
                            instance.categoryLabel,
                            style: TextStyle(
                              color: instance.categoryColor,
                              fontSize: 10,
                              fontWeight: FontWeight.w700,
                            ),
                          ),
                        ),
                      ],
                    ),
                    const SizedBox(height: 3),
                    Text(
                      '${instance.loader}  •  ${instance.version}'
                      '${instance.modsCount > 0 ? '  •  ${instance.modsCount} mods' : ''}',
                      style: const TextStyle(color: AppColors.muted, fontSize: 12),
                    ),
                    if (instance.lastPlayed != null) ...[
                      const SizedBox(height: 2),
                      Text(
                        'Jogado em ${DateFormat('dd/MM/yyyy').format(instance.lastPlayed!)}',
                        style: const TextStyle(color: AppColors.muted, fontSize: 11),
                      ),
                    ],
                  ],
                ),
              ),
              Column(
                crossAxisAlignment: CrossAxisAlignment.end,
                children: [
                  Container(
                    padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 4),
                    decoration: BoxDecoration(
                      color: instance.statusColor.withOpacity(0.15),
                      borderRadius: BorderRadius.circular(8),
                    ),
                    child: Text(
                      instance.statusLabel,
                      style: TextStyle(
                        color: instance.statusColor,
                        fontSize: 11,
                        fontWeight: FontWeight.w700,
                      ),
                    ),
                  ),
                  if (onDelete != null) ...[
                    const SizedBox(height: 6),
                    IconButton(
                      onPressed: onDelete,
                      icon: const Icon(Icons.delete_outline, size: 18),
                      color: AppColors.muted,
                      visualDensity: VisualDensity.compact,
                      tooltip: 'Remover',
                    ),
                  ],
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }
}
