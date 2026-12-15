package com.nextlesson.app;

import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

@CapacitorPlugin(name = "WidgetBridge")
public class WidgetBridgePlugin extends Plugin {
    @PluginMethod
    public void save(PluginCall call) {
        String json = call.getString("json");
        if (json == null) {
            call.reject("no json");
            return;
        }
        WidgetUtil.save(getContext(), json);
        WidgetUtil.updateAll(getContext());
        call.resolve();
    }
}
