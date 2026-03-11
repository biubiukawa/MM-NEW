package com.minecraft.murdermystery.integration;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.utils.Logger;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.File;
import java.io.FileReader;
import java.lang.reflect.Method;

public class CloudNetIntegration {
    
    private final MurderMysteryPlugin plugin;
    private String cachedServiceName;
    
    public CloudNetIntegration(MurderMysteryPlugin plugin) {
        this.plugin = plugin;
    }
    
    public String getServiceName() {
        if (cachedServiceName != null) {
            return cachedServiceName;
        }
        
        cachedServiceName = detectServiceName();
        return cachedServiceName;
    }
    
    private String detectServiceName() {
        String serviceName;
        
        serviceName = tryCloudNetV4InjectionLayer();
        if (serviceName != null) {
            Logger.info("Detected service name via CloudNet v4 InjectionLayer: " + serviceName);
            return serviceName;
        }
        
        serviceName = tryWrapperJson();
        if (serviceName != null) {
            Logger.info("Detected service name via wrapper.json: " + serviceName);
            return serviceName;
        }
        
        serviceName = trySystemProperties();
        if (serviceName != null) {
            Logger.info("Detected service name via system properties: " + serviceName);
            return serviceName;
        }
        
        serviceName = tryEnvironmentVariables();
        if (serviceName != null) {
            Logger.info("Detected service name via environment variables: " + serviceName);
            return serviceName;
        }
        
        Logger.warning("Could not detect CloudNet service name, using 'unknown'");
        return "unknown";
    }
    
    private String tryCloudNetV4InjectionLayer() {
        try {
            Class<?> injectionLayerClass = Class.forName("eu.cloudnetservice.driver.inject.InjectionLayer");
            Method bootMethod = injectionLayerClass.getMethod("boot");
            Object injectionLayer = bootMethod.invoke(null);
            
            Class<?> serviceInfoHolderClass = Class.forName("eu.cloudnetservice.driver.service.ServiceInfoHolder");
            Method instanceMethod = injectionLayerClass.getMethod("instance", Class.class);
            Object serviceInfoHolder = instanceMethod.invoke(injectionLayer, serviceInfoHolderClass);
            
            Method serviceInfoMethod = serviceInfoHolderClass.getMethod("serviceInfo");
            Object serviceInfo = serviceInfoMethod.invoke(serviceInfoHolder);
            
            Method serviceIdMethod = serviceInfo.getClass().getMethod("serviceId");
            Object serviceId = serviceIdMethod.invoke(serviceInfo);
            
            Method nameMethod = serviceId.getClass().getMethod("name");
            return (String) nameMethod.invoke(serviceId);
        } catch (Exception e) {
            return null;
        }
    }
    
    private String tryWrapperJson() {
        try {
            File wrapperFile = new File(".wrapper/wrapper.json");
            if (!wrapperFile.exists()) {
                return null;
            }
            
            JsonObject json = JsonParser.parseReader(new FileReader(wrapperFile)).getAsJsonObject();
            
            if (json.has("serviceConfiguration")) {
                JsonObject serviceConfig = json.getAsJsonObject("serviceConfiguration");
                if (serviceConfig.has("serviceId")) {
                    JsonObject serviceId = serviceConfig.getAsJsonObject("serviceId");
                    String taskName = serviceId.get("taskName").getAsString();
                    int taskServiceId = serviceId.get("taskServiceId").getAsInt();
                    String nameSplitter = serviceId.has("nameSplitter") ? 
                            serviceId.get("nameSplitter").getAsString() : "-";
                    return taskName + nameSplitter + taskServiceId;
                }
            }
            
            return null;
        } catch (Exception e) {
            return null;
        }
    }
    
    private String trySystemProperties() {
        String serviceId = System.getProperty("cloudnet.service.id");
        if (serviceId != null && !serviceId.isEmpty()) {
            return serviceId;
        }
        
        String serviceName = System.getProperty("cloudnet.service.name");
        if (serviceName != null && !serviceName.isEmpty()) {
            return serviceName;
        }
        
        return null;
    }
    
    private String tryEnvironmentVariables() {
        String serviceId = System.getenv("CLOUDNET_SERVICE_ID");
        if (serviceId != null && !serviceId.isEmpty()) {
            return serviceId;
        }
        
        String serviceName = System.getenv("CLOUDNET_SERVICE_NAME");
        if (serviceName != null && !serviceName.isEmpty()) {
            return serviceName;
        }
        
        return null;
    }
    
    public String getServerName() {
        return getServiceName();
    }
    
    public void clearCache() {
        cachedServiceName = null;
    }
}
