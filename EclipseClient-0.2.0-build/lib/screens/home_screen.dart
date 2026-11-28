import 'package:flutter/material.dart';
import 'package:intl/intl.dart';
import 'package:provider/provider.dart';
import '../app_state.dart';
import '../models/instance.dart';
import '../theme/app_theme.dart';

class HomeScreen extends StatelessWidget {
  const HomeScreen({super.key});

  @override
  Widget build(BuildContext context) {
    final state = context.watch<AppState>();
    final inst = state.selectedInstance;
    final isReady = inst.status == InstanceStatus.ready;
    final isUpdating = inst.status == InstanceStatus.updating;
    final isTerror = inst.category == InstanceCategory.terror;

    return ListView(
      padding: const EdgeInsets.fromLTRB(20, 16, 20, 32),
      children: [
        // Hero card
        Container(
          padding: const EdgeInsets.all(24),
          decoration: BoxDecoration(
            borderRadius: BorderRadius.circular(22),
            gradient: LinearGradient(
              begin: Alignment.topLeft,
              end: Alignment.bottomRight,
              colors: isTerror
                  ? const [
                      Color(0xFF3A1218),
                      Color(0xFF1A1014),
                      Color(0xFF12151C),
                    ]
                  : const [
                      Color(0xFF1A1E28),
                      Color(0xFF12151C),
                      Color(0xFF0A0C10),
                    ],
            ),
            border: Border.all(
              color: isTerror ? const Color(0xFF5C2A30) : AppColors.border,
            ),
            boxShadow: [
              BoxShadow(
                color: (isTerror ? AppColors.accent : AppColors.info).withOpacity(0.08),
                blurRadius: 28,
                offset: const Offset(0, 10),
              ),
            ],
          ),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Row(
                children: [
                  Text(inst.icon, style: const TextStyle(fontSize: 28)),
                  const SizedBox(width: 12),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          inst.name,
                          style: const TextStyle(
                            fontSize: 20,
                            fontWeight: FontWeight.w800,
                          ),
                        ),
                        const SizedBox(height: 2),
                        Text(
                          '${inst.loader}  •  Minecraft ${inst.version}',
                          style: const TextStyle(color: AppColors.mutedLight, fontSize: 13),
                        ),
                      ],
                    ),
                  ),
                  _StatusChip(status: inst.status, label: inst.statusLabel, color: inst.statusColor),
                ],
              ),
              const SizedBox(height: 14),
              // Category + mods count
              Row(
                children: [
                  Container(
                    padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
                    decoration: BoxDecoration(
                      color: inst.categoryColor.withOpacity(0.15),
                      borderRadius: BorderRadius.circular(8),
                      border: Border.all(color: inst.categoryColor.withOpacity(0.4)),
                    ),
                    child: Text(
                      inst.categoryLabel.toUpperCase(),
                      style: TextStyle(
                        color: inst.categoryColor,
                        fontSize: 11,
                        fontWeight: FontWeight.w800,
                        letterSpacing: 0.8,
                      ),
                    ),
                  ),
                  if (inst.modsCount > 0) ...[
                    const SizedBox(width: 10),
                    Text(
                      '${inst.modsCount} mods',
                      style: const TextStyle(color: AppColors.muted, fontSize: 12),
                    ),
                  ],
                ],
              ),
              if (inst.description.isNotEmpty) ...[
                const SizedBox(height: 12),
                Text(
                  inst.description,
                  style: const TextStyle(color: Color(0xFFC8BEC0), height: 1.4, fontSize: 13),
                ),
              ],
              const SizedBox(height: 18),
              Text(
                isTerror ? 'Pronto para o pesadelo?' : 'Pronto para jogar?',
                style: const TextStyle(
                  fontSize: 26,
                  fontWeight: FontWeight.w900,
                  height: 1.1,
                  letterSpacing: -0.5,
                ),
              ),
              const SizedBox(height: 6),
              Text(
                isTerror
                    ? 'From the Fog, Cave Dweller e muito mais estão esperando você.'
                    : 'Selecione uma instância e inicie o jogo.',
                style: const TextStyle(color: Color(0xFFC8BEC0), height: 1.4, fontSize: 13),
              ),
              if (inst.lastPlayed != null) ...[
                const SizedBox(height: 10),
                Text(
                  'Última vez: ${DateFormat("dd/MM/yyyy 'às' HH:mm").format(inst.lastPlayed!)}',
                  style: const TextStyle(color: AppColors.muted, fontSize: 12),
                ),
              ],
              const SizedBox(height: 20),
              SizedBox(
                width: double.infinity,
                child: FilledButton.icon(
                  onPressed: isUpdating
                      ? null
                      : () {
                          state.simulatePlay();
                          ScaffoldMessenger.of(context).showSnackBar(
                            SnackBar(
                              content: Text(
                                isReady
                                    ? 'Simulação: iniciando ${inst.name}…'
                                    : 'Simulação: instalando ${inst.name}…',
                              ),
                            ),
                          );
                        },
                  icon: Icon(isUpdating ? Icons.hourglass_top_rounded : Icons.play_arrow_rounded),
                  label: Text(
                    isUpdating
                        ? 'INSTALANDO…'
                        : isReady
                            ? 'JOGAR'
                            : 'INSTALAR E JOGAR',
                    style: const TextStyle(fontWeight: FontWeight.w900, letterSpacing: 1.1),
                  ),
                  style: FilledButton.styleFrom(
                    padding: const EdgeInsets.symmetric(vertical: 16),
                    backgroundColor: isUpdating ? AppColors.border : AppColors.accent,
                  ),
                ),
              ),
            ],
          ),
        ),

        // Mods preview (só se tiver mods)
        if (inst.mods.isNotEmpty) ...[
          const SizedBox(height: 24),
          const _SectionHeader(title: 'Mods principais'),
          const SizedBox(height: 10),
          Wrap(
            spacing: 8,
            runSpacing: 8,
            children: inst.mods.take(8).map((mod) {
              return Container(
                padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 7),
                decoration: BoxDecoration(
                  color: AppColors.panel,
                  borderRadius: BorderRadius.circular(10),
                  border: Border.all(color: AppColors.border),
                ),
                child: Text(
                  mod,
                  style: const TextStyle(fontSize: 12, fontWeight: FontWeight.w600),
                ),
              );
            }).toList(),
          ),
          if (inst.mods.length > 8)
            Padding(
              padding: const EdgeInsets.only(top: 8),
              child: Text(
                '+${inst.mods.length - 8} mods…',
                style: const TextStyle(color: AppColors.muted, fontSize: 12),
              ),
            ),
        ],

        const SizedBox(height: 28),
        const _SectionHeader(title: 'Instâncias de Terror', action: 'Ver todas'),
        const SizedBox(height: 12),
        SizedBox(
          height: 140,
          child: ListView.separated(
            scrollDirection: Axis.horizontal,
            itemCount: state.terrorInstances.length,
            separatorBuilder: (_, __) => const SizedBox(width: 12),
            itemBuilder: (context, i) {
              final item = state.terrorInstances[i];
              final selected = item.id == state.selectedInstanceId;
              return _QuickInstanceCard(
                instance: item,
                selected: selected,
                onTap: () => state.selectInstance(item.id),
              );
            },
          ),
        ),

        const SizedBox(height: 24),
        const _SectionHeader(title: 'Todas as instâncias'),
        const SizedBox(height: 12),
        SizedBox(
          height: 130,
          child: ListView.separated(
            scrollDirection: Axis.horizontal,
            itemCount: state.instances.length,
            separatorBuilder: (_, __) => const SizedBox(width: 12),
            itemBuilder: (context, i) {
              final item = state.instances[i];
              final selected = item.id == state.selectedInstanceId;
              return _QuickInstanceCard(
                instance: item,
                selected: selected,
                onTap: () => state.selectInstance(item.id),
              );
            },
          ),
        ),

        const SizedBox(height: 28),
        const _SectionHeader(title: 'Acesso rápido'),
        const SizedBox(height: 12),
        Row(
          children: [
            Expanded(
              child: _ActionCard(
                icon: Icons.add_box_rounded,
                title: 'Nova instância',
                subtitle: 'Criar perfil',
                onTap: () => state.setPage(1),
              ),
            ),
            const SizedBox(width: 12),
            Expanded(
              child: _ActionCard(
                icon: Icons.person_add_alt_1_rounded,
                title: 'Contas',
                subtitle: state.activeAccount.typeLabel,
                onTap: () => state.setPage(2),
              ),
            ),
          ],
        ),

        const SizedBox(height: 20),
        Card(
          child: Padding(
            padding: const EdgeInsets.all(16),
            child: Row(
              children: [
                Icon(Icons.info_outline_rounded, color: AppColors.accent.withOpacity(0.9)),
                const SizedBox(width: 12),
                const Expanded(
                  child: Text(
                    'Eclipse Client 0.2.1 — protótipo. Interface atualizada com foco em Terror. Execução real do Minecraft ainda não implementada.',
                    style: TextStyle(color: AppColors.muted, fontSize: 12, height: 1.4),
                  ),
                ),
              ],
            ),
          ),
        ),
      ],
    );
  }
}

class _StatusChip extends StatelessWidget {
  final InstanceStatus status;
  final String label;
  final Color color;

  const _StatusChip({required this.status, required this.label, required this.color});

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 5),
      decoration: BoxDecoration(
        color: color.withOpacity(0.15),
        borderRadius: BorderRadius.circular(20),
        border: Border.all(color: color.withOpacity(0.35)),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Container(
            width: 7,
            height: 7,
            decoration: BoxDecoration(color: color, shape: BoxShape.circle),
          ),
          const SizedBox(width: 6),
          Text(
            label,
            style: TextStyle(color: color, fontSize: 11, fontWeight: FontWeight.w700),
          ),
        ],
      ),
    );
  }
}

class _SectionHeader extends StatelessWidget {
  final String title;
  final String? action;

  const _SectionHeader({required this.title, this.action});

  @override
  Widget build(BuildContext context) {
    return Row(
      children: [
        Text(
          title,
          style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w800),
        ),
        const Spacer(),
        if (action != null)
          Text(
            action!,
            style: const TextStyle(color: AppColors.accent, fontSize: 13, fontWeight: FontWeight.w600),
          ),
      ],
    );
  }
}

class _QuickInstanceCard extends StatelessWidget {
  final GameInstance instance;
  final bool selected;
  final VoidCallback onTap;

  const _QuickInstanceCard({
    required this.instance,
    required this.selected,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    final isTerror = instance.category == InstanceCategory.terror;

    return GestureDetector(
      onTap: onTap,
      child: AnimatedContainer(
        duration: const Duration(milliseconds: 180),
        width: 150,
        padding: const EdgeInsets.all(14),
        decoration: BoxDecoration(
          borderRadius: BorderRadius.circular(16),
          color: selected ? AppColors.panel : AppColors.surfaceElevated,
          border: Border.all(
            color: selected
                ? (isTerror ? AppColors.accent : AppColors.info)
                : AppColors.border,
            width: selected ? 1.5 : 1,
          ),
        ),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                Text(instance.icon, style: const TextStyle(fontSize: 22)),
                const Spacer(),
                if (selected)
                  Icon(
                    Icons.check_circle_rounded,
                    size: 16,
                    color: isTerror ? AppColors.accent : AppColors.info,
                  ),
              ],
            ),
            const SizedBox(height: 10),
            Text(
              instance.name,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 13),
            ),
            const SizedBox(height: 2),
            Text(
              '${instance.loader} ${instance.version}',
              style: const TextStyle(color: AppColors.muted, fontSize: 11),
            ),
            const Spacer(),
            Text(
              instance.categoryLabel,
              style: TextStyle(
                color: instance.categoryColor,
                fontSize: 10,
                fontWeight: FontWeight.w700,
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _ActionCard extends StatelessWidget {
  final IconData icon;
  final String title;
  final String subtitle;
  final VoidCallback onTap;

  const _ActionCard({
    required this.icon,
    required this.title,
    required this.subtitle,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    return GestureDetector(
      onTap: onTap,
      child: Container(
        padding: const EdgeInsets.all(16),
        decoration: BoxDecoration(
          color: AppColors.panel,
          borderRadius: BorderRadius.circular(16),
          border: Border.all(color: AppColors.border),
        ),
        child: Row(
          children: [
            Icon(icon, color: AppColors.accent, size: 26),
            const SizedBox(width: 12),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(title, style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 14)),
                  Text(subtitle, style: const TextStyle(color: AppColors.muted, fontSize: 12)),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }
}
