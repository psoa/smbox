package br.com.psoa.smbox;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.concurrent.Worker;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebView;
import javafx.stage.Stage;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.web.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.event.EventListener;

import br.com.psoa.smbox.desktop.DesktopLinkOpener;
import br.com.psoa.smbox.desktop.ExternalLinkOpener;
import br.com.psoa.smbox.desktop.HostServicesLinkOpener;
import br.com.psoa.smbox.desktop.NavigationPolicy;

import java.io.InputStream;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

@SpringBootApplication
public class SmboxApplication extends Application {

    private static ConfigurableApplicationContext springContext;
    private static final CompletableFuture<Integer> portFuture = new CompletableFuture<>();

    @Override
    public void init() {
        SmboxPaths.ensureDirectories();
        try {
            springContext = new SpringApplicationBuilder(SmboxApplication.class)
                .headless(false)
                .properties(
                    "server.address=127.0.0.1",
                    "server.port=0",
                    "spring.datasource.url=" + SmboxPaths.jdbcUrl()
                )
                .run(getParameters().getRaw().toArray(new String[0]));
        } catch (Exception e) {
            portFuture.completeExceptionally(e);
            throw e;
        }
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady(ApplicationReadyEvent event) {
        // Mock-environment tests have no real web server; the desktop app always does.
        if (event.getApplicationContext() instanceof WebServerApplicationContext context) {
            portFuture.complete(context.getWebServer().getPort());
        }
    }

    @Override
    public void start(Stage stage) throws Exception {
        int port = portFuture.get(60, TimeUnit.SECONDS);
        ExternalLinkOpener opener = new HostServicesLinkOpener(getHostServices());
        springContext.getBean(DesktopLinkOpener.class).setDelegate(opener);

        WebView webView = new WebView();
        WebEngine engine = webView.getEngine();
        guardNavigation(engine, port, opener);
        engine.load("http://127.0.0.1:" + port + "/");
        stage.setScene(new Scene(webView));
        stage.setTitle("Smbox");
        loadIcon(stage);
        WindowPrefs.restore(stage);
        stage.setOnCloseRequest(e -> {
            WindowPrefs.save(stage);
            Platform.exit();
        });
        stage.show();
    }

    @Override
    public void stop() {
        if (springContext != null) {
            springContext.close();
        }
    }

    // The window only ever shows the app: loads elsewhere are cancelled (allowed links go to
    // the system browser) and pop-ups (target=_blank, window.open) are never created.
    // Cancelling leaves the current page in place and starts no new load, so it can't loop.
    private static void guardNavigation(WebEngine engine, int port, ExternalLinkOpener opener) {
        engine.setCreatePopupHandler(features -> null);
        Worker<Void> worker = engine.getLoadWorker();
        worker.stateProperty().addListener((observable, previous, state) -> {
            if (state != Worker.State.SCHEDULED) {
                return;
            }
            NavigationPolicy.Decision decision = NavigationPolicy.decide(engine.getLocation(), port);
            if (decision.action() == NavigationPolicy.Action.ALLOW) {
                return;
            }
            Platform.runLater(worker::cancel);
            decision.external().ifPresent(opener::open);
        });
    }

    private static void loadIcon(Stage stage) {
        try (InputStream in = SmboxApplication.class.getResourceAsStream("/icons/smbox.png")) {
            if (in != null) {
                stage.getIcons().add(new Image(in));
            }
        } catch (Exception ignored) {
        }
    }
}
