package com.ildemselcuk.smartcatalog.seed;

import com.ildemselcuk.smartcatalog.application.SmartFeatureApplicationService;
import com.ildemselcuk.smartcatalog.application.SmartModelApplicationService;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;

@ApplicationScoped
public class DemoDataSeeder {

    private final SmartModelApplicationService modelService;
    private final SmartFeatureApplicationService featureService;

    @ConfigProperty(name = "app.seed.enabled", defaultValue = "true")
    boolean enabled;

    @Inject
    public DemoDataSeeder(
            SmartModelApplicationService modelService,
            SmartFeatureApplicationService featureService) {
        this.modelService = modelService;
        this.featureService = featureService;
    }

    void seed(@Observes StartupEvent event) {
        if (!enabled) {
            return;
        }

        createModelIfMissing("remote-camera", "Remotely Controllable Camera", "DEVICE", "CAMERA");
        createModelIfMissing("smart-watch", "Smart Watch", "DEVICE", "WEARABLE");
        createModelIfMissing("open-weather", "Open Weather Service", "SERVICE", "WEATHER");
        createModelIfMissing("movie-database", "Movie Database Service", "SERVICE", "MOVIE");

        createFeatureIfMissing(
                "take-screenshot", "remote-camera", "Take Camera Screenshot", "COMMAND", "IMAGE");
        createFeatureIfMissing(
                "get-live-video-url", "remote-camera", "Get Camera Live Video URL", "QUERY", "VIDEO");
        createFeatureIfMissing(
                "get-daily-calories", "smart-watch", "Get Calories Burned for a Day", "QUERY", "HEALTH");
        createFeatureIfMissing(
                "get-weekly-forecast", "open-weather", "Get Weekly Forecast in a City", "QUERY", "FORECAST");
        createFeatureIfMissing(
                "get-daily-forecast", "open-weather", "Get Daily Forecast for a State", "QUERY", "FORECAST");
        createFeatureIfMissing(
                "search-movie", "movie-database", "Search Movie", "QUERY", "SEARCH");
    }

    private void createModelIfMissing(String identifier, String name, String type, String category) {
        if (modelService.search(identifier, "", "", "").isEmpty()) {
            modelService.create(identifier, name, type, category);
        }
    }

    private void createFeatureIfMissing(
            String identifier,
            String smartModelIdentifier,
            String name,
            String type,
            String category) {
        if (featureService.search("", identifier, "", "", "").isEmpty()) {
            featureService.create(identifier, smartModelIdentifier, name, type, category);
        }
    }
}

