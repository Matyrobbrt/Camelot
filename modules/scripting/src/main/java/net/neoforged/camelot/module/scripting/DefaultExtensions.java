package net.neoforged.camelot.module.scripting;

import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.ISnowflake;
import net.dv8tion.jda.api.entities.Role;
import net.neoforged.camelot.module.scripting.ap.ScriptExtensionFunction;

import java.util.List;

public class DefaultExtensions {
    @ScriptExtensionFunction(field = true)
    static String name(Guild guild) {
        return guild.getName();
    }
    @ScriptExtensionFunction(field = true)
    static String iconUrl(Guild guild) {
        return guild.getIconUrl();
    }
    @ScriptExtensionFunction(field = true)
    static int memberCount(Guild guild) {
        return guild.getMemberCount();
    }
    @ScriptExtensionFunction
    static List<Role> getRoles(Guild guild) {
        return guild.getRoles();
    }

    @ScriptExtensionFunction(field = true)
    static String name(Role role) {
        return role.getName();
    }

    /**
     * The primary colour of this role.
     */
    @ScriptExtensionFunction(field = true)
    static int color(Role role) {
        return role.getColors().getPrimaryRaw();
    }
    @ScriptExtensionFunction(field = true)
    static Guild guild(Role role) {
        return role.getGuild();
    }

    @ScriptExtensionFunction(field = true)
    static long id(ISnowflake snowflake) {
        return snowflake.getIdLong();
    }
}
