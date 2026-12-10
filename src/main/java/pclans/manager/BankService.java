package pclans.manager;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;
import pclans.PClans;

public final class BankService {

    private final PClans plugin;
    private Economy economy;

    public BankService(PClans plugin) {
        this.plugin = plugin;
    }

    private Economy economy() {
        if (economy == null && plugin.getServer().getPluginManager().getPlugin("Vault") != null) {
            RegisteredServiceProvider<Economy> provider = plugin.getServer().getServicesManager()
                    .getRegistration(Economy.class);
            if (provider != null) {
                economy = provider.getProvider();
            }
        }
        return economy;
    }

    public boolean available() {
        return economy() != null;
    }

    public double balance(OfflinePlayer player) {
        Economy eco = economy();
        return eco == null ? 0 : eco.getBalance(player);
    }

    public boolean take(OfflinePlayer player, double amount) {
        Economy eco = economy();
        if (eco == null) {
            return false;
        }
        if (amount <= 0) {
            return true;
        }
        if (!eco.has(player, amount)) {
            return false;
        }
        try {
            return eco.withdrawPlayer(player, amount).transactionSuccess();
        } catch (RuntimeException ex) {
            warn(ex);
            return false;
        }
    }

    public boolean give(OfflinePlayer player, double amount) {
        Economy eco = economy();
        if (eco == null || amount <= 0) {
            return false;
        }
        try {
            return eco.depositPlayer(player, amount).transactionSuccess();
        } catch (RuntimeException ex) {
            warn(ex);
            String command = plugin.getConfig().getString("bank.fallback-give-command", "");
            if (command == null || command.isBlank() || player.getName() == null) {
                return false;
            }
            plugin.getServer().dispatchCommand(plugin.getServer().getConsoleSender(),
                    command.replace("%player%", player.getName()).replace("%amount%", String.valueOf(amount)));
            return true;
        }
    }

    private void warn(RuntimeException ex) {
        plugin.getLogger().warning("O plugin de economia recusou a transacao: " + ex.getMessage());
    }
}
