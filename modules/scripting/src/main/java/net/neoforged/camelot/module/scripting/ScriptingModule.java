
package net.neoforged.camelot.module.scripting;

import com.jagrosh.jdautilities.command.CommandClientBuilder;
import com.jagrosh.jdautilities.command.SlashCommand;
import com.jagrosh.jdautilities.command.SlashCommandEvent;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.OptionData;
import net.neoforged.camelot.ModuleProvider;
import net.neoforged.camelot.ap.RegisterCamelotModule;
import net.neoforged.camelot.config.module.Scripting;
import net.neoforged.camelot.module.api.CamelotModule;
import net.neoforged.camelot.module.scripting.ap.ScriptFunction;
import net.neoforged.camelot.module.scripting.engine.ScriptContext;
import net.neoforged.camelot.module.scripting.engine.ScriptingEngine;
import net.neoforged.camelot.services.ServiceRegistrar;

import java.util.List;

@RegisterCamelotModule
public class ScriptingModule extends CamelotModule.Base<Scripting> {

    private final ScriptingEngine engine;

    public ScriptingModule(ModuleProvider.Context context) {
        super(context, Scripting.class);
        this.engine = new ScriptingEngine();
    }

    @Override
    public void setup(JDA jda) {
        bot().getServices(ScriptingEngineSetupService.class)
                .forEach(service -> service.setup(engine));
    }

    @Override
    public void registerCommands(CommandClientBuilder builder) {
        builder.addSlashCommand(new SlashCommand() {
            {
                name = "plstest";
                options = List.of(new OptionData(OptionType.STRING, "arg", "the arg"));
            }

            @Override
            protected void execute(SlashCommandEvent slashCommandEvent) {
                try (var ctx = newContext()) {
                    ctx.addParameter("guild", slashCommandEvent.getGuild());
                    ctx.addParameter("reply", new Replier() {
                        @Override
                        public void execute(String reply) {
                            slashCommandEvent.reply(reply).complete();
                        }
                    });
                    ctx.evaluate(slashCommandEvent.optString("arg"));
                }
            }
        });
        builder.addSlashCommand(new SlashCommand() {
            {
                name = "gentd";
            }

            @Override
            protected void execute(SlashCommandEvent slashCommandEvent) {
                slashCommandEvent.reply("```ts\n" + engine.generateTypeDefinition() + "\n```").queue();
            }
        });
    }

    @Override
    public void registerServices(ServiceRegistrar registrar) {
        registrar.register(ScriptingEngineSetupService.class, eng -> {
            eng.registerExtensionFunctions(DefaultExtensions.class);
            eng.registerTypes(Replier.class);
        });
    }

    public ScriptContext newContext() {
        return engine.newContext();
    }

    @Override
    public String id() {
        return "scripting";
    }

    public interface Replier {
        @ScriptFunction
        void execute(String reply);
    }
}
