import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../app_state.dart';
import '../models/account.dart';
import '../theme/app_theme.dart';

class AccountsScreen extends StatelessWidget {
  const AccountsScreen({super.key});

  @override
  Widget build(BuildContext context) {
    final state = context.watch<AppState>();

    return ListView(
      padding: const EdgeInsets.fromLTRB(20, 16, 20, 32),
      children: [
        const Text(
          'Contas',
          style: TextStyle(fontSize: 24, fontWeight: FontWeight.w900),
        ),
        const SizedBox(height: 4),
        const Text(
          'Escolha o perfil que será usado quando o runtime estiver pronto.',
          style: TextStyle(color: AppColors.muted, fontSize: 13),
        ),
        const SizedBox(height: 22),

        // Microsoft
        _AccountTypeCard(
          title: 'Microsoft',
          description:
              'Login oficial via navegador (OAuth). Necessário ter Minecraft: Java Edition. Tokens serão armazenados de forma segura pelo sistema.',
          icon: Icons.verified_user_rounded,
          color: const Color(0xFF5B9CFF),
          isSelected: state.activeAccount.type == AccountType.microsoft,
          onTap: () {
            ScaffoldMessenger.of(context).showSnackBar(
              const SnackBar(
                content: Text('Login Microsoft (OAuth) será implementado na próxima etapa.'),
              ),
            );
          },
          trailing: OutlinedButton(
            onPressed: () {
              ScaffoldMessenger.of(context).showSnackBar(
                const SnackBar(content: Text('Fluxo OAuth ainda não disponível neste protótipo.')),
              );
            },
            child: const Text('Entrar'),
          ),
        ),

        const SizedBox(height: 12),

        // Offline
        _AccountTypeCard(
          title: 'Offline',
          description:
              'Perfil local para servidores que aceitam jogadores sem autenticação. Não contorna proteção de servidores online.',
          icon: Icons.person_outline_rounded,
          color: AppColors.accent,
          isSelected: state.activeAccount.type == AccountType.offline,
          onTap: () {
            final offline = state.accounts.where((a) => a.type == AccountType.offline);
            if (offline.isNotEmpty) {
              state.setActiveAccount(offline.first.id);
            } else {
              state.addAccount(Account(
                id: 'offline-${DateTime.now().millisecondsSinceEpoch}',
                name: 'Player',
                type: AccountType.offline,
              ));
            }
          },
        ),

        const SizedBox(height: 24),
        const Text(
          'PERFIL ATIVO',
          style: TextStyle(
            color: AppColors.muted,
            fontSize: 11,
            fontWeight: FontWeight.w800,
            letterSpacing: 1.2,
          ),
        ),
        const SizedBox(height: 10),
        Card(
          child: Padding(
            padding: const EdgeInsets.all(16),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  children: [
                    Container(
                      width: 44,
                      height: 44,
                      decoration: BoxDecoration(
                        gradient: LinearGradient(
                          colors: state.activeAccount.type == AccountType.microsoft
                              ? [const Color(0xFF5B9CFF), const Color(0xFF2B5A9E)]
                              : [AppColors.accentSoft, AppColors.accentDim],
                        ),
                        borderRadius: BorderRadius.circular(12),
                      ),
                      child: Center(
                        child: Text(
                          state.activeAccount.name.isNotEmpty
                              ? state.activeAccount.name[0].toUpperCase()
                              : '?',
                          style: const TextStyle(
                            fontWeight: FontWeight.w900,
                            fontSize: 18,
                            color: Colors.white,
                          ),
                        ),
                      ),
                    ),
                    const SizedBox(width: 14),
                    Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(
                            state.activeAccount.name,
                            style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 16),
                          ),
                          Text(
                            state.activeAccount.typeLabel,
                            style: const TextStyle(color: AppColors.muted, fontSize: 13),
                          ),
                        ],
                      ),
                    ),
                    Container(
                      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 5),
                      decoration: BoxDecoration(
                        color: AppColors.success.withOpacity(0.15),
                        borderRadius: BorderRadius.circular(8),
                      ),
                      child: const Text(
                        'Ativo',
                        style: TextStyle(
                          color: AppColors.success,
                          fontSize: 11,
                          fontWeight: FontWeight.w700,
                        ),
                      ),
                    ),
                  ],
                ),
                if (state.activeAccount.type == AccountType.offline) ...[
                  const SizedBox(height: 16),
                  TextField(
                    decoration: const InputDecoration(
                      labelText: 'Nome do perfil offline',
                      prefixIcon: Icon(Icons.badge_outlined),
                    ),
                    controller: TextEditingController(text: state.activeAccount.name)
                      ..selection = TextSelection.collapsed(offset: state.activeAccount.name.length),
                    onChanged: state.updateOfflineName,
                  ),
                ],
              ],
            ),
          ),
        ),

        const SizedBox(height: 16),
        Card(
          child: Padding(
            padding: const EdgeInsets.all(14),
            child: Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Icon(Icons.shield_outlined, color: AppColors.info.withOpacity(0.9), size: 22),
                const SizedBox(width: 12),
                const Expanded(
                  child: Text(
                    'Nunca pedimos sua senha da Microsoft. O login oficial usará o fluxo OAuth do sistema. Tokens ficam no armazenamento seguro do dispositivo.',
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

class _AccountTypeCard extends StatelessWidget {
  final String title;
  final String description;
  final IconData icon;
  final Color color;
  final bool isSelected;
  final VoidCallback onTap;
  final Widget? trailing;

  const _AccountTypeCard({
    required this.title,
    required this.description,
    required this.icon,
    required this.color,
    required this.isSelected,
    required this.onTap,
    this.trailing,
  });

  @override
  Widget build(BuildContext context) {
    return Material(
      color: Colors.transparent,
      child: InkWell(
        onTap: onTap,
        borderRadius: BorderRadius.circular(16),
        child: AnimatedContainer(
          duration: const Duration(milliseconds: 160),
          padding: const EdgeInsets.all(16),
          decoration: BoxDecoration(
            color: isSelected ? color.withOpacity(0.08) : AppColors.panel,
            borderRadius: BorderRadius.circular(16),
            border: Border.all(
              color: isSelected ? color.withOpacity(0.45) : AppColors.border,
              width: isSelected ? 1.5 : 1,
            ),
          ),
          child: Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Container(
                width: 44,
                height: 44,
                decoration: BoxDecoration(
                  color: color.withOpacity(0.15),
                  borderRadius: BorderRadius.circular(12),
                ),
                child: Icon(icon, color: color, size: 24),
              ),
              const SizedBox(width: 14),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(title, style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 15)),
                    const SizedBox(height: 4),
                    Text(
                      description,
                      style: const TextStyle(color: AppColors.muted, fontSize: 12, height: 1.35),
                    ),
                    if (trailing != null) ...[
                      const SizedBox(height: 12),
                      trailing!,
                    ],
                  ],
                ),
              ),
              if (isSelected)
                Icon(Icons.check_circle_rounded, color: color, size: 22),
            ],
          ),
        ),
      ),
    );
  }
}
