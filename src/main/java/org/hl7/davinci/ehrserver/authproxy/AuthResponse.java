package org.hl7.davinci.ehrserver.authproxy;


import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.UUID;

public class AuthResponse {
  private String launch_id;

  AuthResponse() {
    this.launch_id = UUID.randomUUID().toString();
  }

  @JsonProperty("launch_id")
  public String getlaunch_id() {
    return launch_id;
  }



}
