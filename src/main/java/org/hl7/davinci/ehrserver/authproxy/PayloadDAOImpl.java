package org.hl7.davinci.ehrserver.authproxy;

import org.hl7.davinci.ehrserver.requestgenerator.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import jakarta.annotation.PostConstruct;
import javax.sql.DataSource;

import java.util.List;

public class PayloadDAOImpl implements PayloadDAO {

  static final Logger logger = LoggerFactory.getLogger(PayloadDAOImpl.class);

  @Autowired
  private DataSource dataSource;

  private JdbcTemplate jdbcTemplate;


  @PostConstruct
  public void setJdbcTemplate() {
    jdbcTemplate = new JdbcTemplate(dataSource);
    try {
      jdbcTemplate.execute("Create table appcontext (launchId varchar(255) primary key, launchUrl varchar(212) NOT NULL, patient varchar(128) NOT NULL, appContext clob, launchCode varchar(512), redirectUri varchar(512))");

      logger.info("PayloadDAOImpl: AppContext table created in database");

    } catch (Exception e) {
      System.out.println(e);
      logger.info("PayloadDAOImpl: AppContext table already exists");
    }
  }


  @Override
  public void createPayload(Payload payload) {
    String sql = "insert into appcontext (launchId, launchUrl, patient, appContext) values (?, ?, ?, ?)";
    jdbcTemplate.update(sql, payload.getLaunchId(), payload.getLaunchUrl(), payload.getPatient(), payload.getAppContext());
    logger.info("Created payload: " + payload.toString());
  }

  @Override
  public Payload getPayload(String launchId) {
    String sql = "select * from appcontext where launchId = ?";
    List<Payload> payloads = jdbcTemplate.query(sql, new Object[]{launchId}, new PayloadMapper());
    if(payloads.size()>0) {
      return payloads.get(0);
    } else {
      throw new ResourceNotFoundException();
    }
  }

  @Override
  public void updateCode(String launchId, String launchCode) {
    String sql = "update appcontext set launchCode = ? where launchId = ?";
    jdbcTemplate.update(sql, launchCode, launchId);
    logger.info("Updated Record with ID = " + launchId);
  }

  @Override
  public Payload findContextByCode(String launchCode) {
    String sql = "select * from appcontext where launchCode = ?";
    List<Payload> payloads = jdbcTemplate.query(sql, new Object[]{launchCode}, new PayloadMapper());
    if(payloads.size()>0) {
      return payloads.get(0);
    } else {
      return null;
    }

  }

  @Override
  public void updateRedirect(String launchId, String redirectUri) {
    String sql = "update appcontext set redirectUri = ? where launchId = ?";
    jdbcTemplate.update(sql, redirectUri, launchId);
    logger.info("Updated Record with ID = " + launchId);
  }
}

