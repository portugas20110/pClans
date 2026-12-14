package pclans;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;
import pclans.command.ClanCommand;
import pclans.hook.PClansExpansion;
import pclans.listener.AdminListener;
import pclans.listener.GameListener;
import pclans.manager.AllianceService;
import pclans.manager.BankLogService;
import pclans.manager.BankService;
import pclans.manager.ClanActions;
import pclans.manager.ClanManager;
import pclans.manager.KillLimiter;
import pclans.manager.LeagueManager;
import pclans.manager.ClanChat;
import pclans.manager.PromptManager;
import pclans.manager.RoleManager;
import pclans.manager.VaultService;
import pclans.menu.MenuListener;
import pclans.util.Messages;
import pclans.war.WarManager;

public final class PClans extends JavaPlugin {

    private Messages messages;
    private RoleManager roles;
    private LeagueManager leagues;
    private ClanManager clans;
    private KillLimiter limiter;
    private BankService bank;
    private BankLogService logs;
    private PromptManager prompts;
    private ClanChat chat;
    private ClanActions actions;
    private AllianceService alliances;
    private VaultService vaults;
    private WarManager wars;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        messages = new Messages(this);
        messages.load();
        roles = new RoleManager(this);
        roles.load();
        leagues = new LeagueManager(this);
        leagues.load();
        clans = new ClanManager(this);
        clans.load();
        limiter = new KillLimiter(this);
        limiter.load();
        bank = new BankService(this);
        logs = new BankLogService(this);
        logs.load();
        prompts = new PromptManager(this);
        chat = new ClanChat(this);
        actions = new ClanActions(this);
        alliances = new AllianceService(this);
        vaults = new VaultService(this);
        vaults.load();
        wars = new WarManager(this);

        getServer().getPluginManager().registerEvents(new MenuListener(), this);
        getServer().getPluginManager().registerEvents(new GameListener(this), this);
        getServer().getPluginManager().registerEvents(new AdminListener(this), this);
        getServer().getPluginManager().registerEvents(prompts, this);
        getServer().getPluginManager().registerEvents(chat, this);
        getServer().getPluginManager().registerEvents(wars, this);
        getServer().getPluginManager().registerEvents(vaults, this);

        PluginCommand command = getCommand("clan");
        if (command != null) {
            ClanCommand executor = new ClanCommand(this);
            command.setExecutor(executor);
            command.setTabCompleter(executor);
        }

        if (getServer().getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new PClansExpansion(this).register();
        }
        if (getServer().getPluginManager().getPlugin("Vault") == null) {
            getLogger().warning("Vault nao encontrado. O banco do clan ficara indisponivel.");
        }
    }

    @Override
    public void onDisable() {
        if (wars != null) {
            wars.shutdown();
        }
        if (clans != null) {
            clans.saveNow();
        }
        if (logs != null) {
            logs.saveNow();
        }
        if (limiter != null) {
            limiter.save();
        }
        if (vaults != null) {
            vaults.saveNow();
        }
    }

    public void reloadAll() {
        reloadConfig();
        messages.load();
        roles.load();
        leagues.load();
        wars.reload();
    }

    public Messages messages() {
        return messages;
    }

    public RoleManager roles() {
        return roles;
    }

    public LeagueManager leagues() {
        return leagues;
    }

    public ClanManager clans() {
        return clans;
    }

    public KillLimiter limiter() {
        return limiter;
    }

    public BankService bank() {
        return bank;
    }

    public BankLogService logs() {
        return logs;
    }

    public ClanChat chat() {
        return chat;
    }

    public PromptManager prompts() {
        return prompts;
    }

    public ClanActions actions() {
        return actions;
    }

    public AllianceService alliances() {
        return alliances;
    }

    public VaultService vaults() {
        return vaults;
    }

    public WarManager wars() {
        return wars;
    }
}
