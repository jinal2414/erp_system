package org.bisag.metadata;

import java.util.TimeZone;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.web.servlet.support.SpringBootServletInitializer;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class MppwdCbfApi extends SpringBootServletInitializer {

  static {
    try {
      Class.forName("org.postgresql.Driver");
    } catch (ClassNotFoundException e) {
      throw new IllegalStateException(
          "PostgreSQL JDBC driver not on classpath. Add postgresql dependency or place postgresql.jar in Tomcat lib.",
          e);
    }
  }

  public static void main(String[] args) {
    TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"));
    SpringApplication.run(MppwdCbfApi.class, args);
  }

  @Override
  protected SpringApplicationBuilder configure(SpringApplicationBuilder application) {
    return application.sources(MppwdCbfApi.class);
  }

  @EventListener(ApplicationReadyEvent.class)
  public void onReady() {
    System.out.println("MPPWD API running"
        + (SERVER_PORT != 0 ? (" on PORT " + SERVER_PORT) : "") + " \ud83d\ude80");
  }

  private static int SERVER_PORT;

  @Value("${server.port}")
  public void setServerPort(int port) {
    SERVER_PORT = port;
  }

}
