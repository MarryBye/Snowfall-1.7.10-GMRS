package com.marrybye.snowfall.client;

import com.marrybye.configui.client.ConfigUiFactory;
import com.marrybye.snowfall.Snowfall;

public class SnowConfigScreenFactory extends ConfigUiFactory {

    public SnowConfigScreenFactory() {
        super(Snowfall.MODID, SnowConfigScreen.class);
    }
}
