package net.neoforged.camelot.module.scripting;

import net.neoforged.camelot.module.scripting.engine.ScriptingEngine;
import net.neoforged.camelot.services.CamelotService;

public interface ScriptingEngineSetupService extends CamelotService {
    void setup(ScriptingEngine engine);
}
