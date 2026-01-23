package com.example.acessibilityrater.engine;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.util.concurrent.TimeUnit;

@Component
public class SreCliValidator {

    private static final Logger logger = LoggerFactory.getLogger(SreCliValidator.class);

    public String getSpeech(String mathmlXML) {
        Process process = null;
        try {

            String cleanXML = mathmlXML.replace("\n", " ").replace("\r", " ").trim();

            ProcessBuilder builder = new ProcessBuilder("sre", "-p");
            builder.redirectErrorStream(true);
            process = builder.start();

            try (OutputStream os = process.getOutputStream()) {
                os.write(cleanXML.getBytes());
                os.flush();
            }

            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append(" ");
                }
            }

            if (!process.waitFor(2, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return "ERR: TIMEOUT_CLI";
            }

            String result = output.toString().trim();

            if (result.isEmpty()) return "ERR: EMPTY_RESPONSE";

            return result;

        } catch (Exception e) {
            logger.error("Erro ao executar SRE CLI", e);
            return "ERR: " + e.getMessage();
        } finally {
            if (process != null && process.isAlive()) {
                process.destroy();
            }
        }
    }
}