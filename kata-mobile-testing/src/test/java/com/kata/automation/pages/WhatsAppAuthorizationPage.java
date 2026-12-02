package com.kata.automation.pages;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Locale;
import java.util.Properties;

import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.support.ui.WebDriverWait;

import com.kata.automation.utils.DriverManager;

import io.appium.java_client.android.AndroidDriver;

/** Responde la autorización en la cuenta de WhatsApp de pruebas del mismo Android. */
final class WhatsAppAuthorizationPage extends BasePage {
    private static final String PACKAGE = "com.whatsapp";
    private static final String BANK = "Banco W S. A.";
    private static final By CHAT_ROW = By.xpath("//*[@resource-id='com.whatsapp:id/conversations_row_contact_name'"
            + " and @text=" + xpathLiteral(BANK) + "]");
    private static final By CHAT_HEADER = By.xpath("//*[@resource-id='com.whatsapp:id/conversation_contact_name'"
            + " and @text=" + xpathLiteral(BANK) + "]");
    private static final By SCROLL_BOTTOM = By.id("com.whatsapp:id/scroll_bottom");
    private static final By LATEST_TEMPLATE = By.xpath("(//*[@resource-id='com.whatsapp:id/template_message'])[last()]"
            + "[.//*[@resource-id='com.whatsapp:id/title' and @text='Autorizaciones_Microcrédito.pdf']]");
    private static final By ACCEPT = By.xpath(".//*[@resource-id='com.whatsapp:id/template_message_button_1'"
            + " and @clickable='true'][.//*[@resource-id='com.whatsapp:id/template_button_text' and @text='Si']]");
    private static final By FINALIZE = By.xpath("(//*[@resource-id='com.whatsapp:id/button_container'"
            + " and @clickable='true'][.//*[@resource-id='com.whatsapp:id/button_content' and @text='Finalizar']])[last()]");

    WhatsAppAuthorizationPage(AndroidDriver driver) {
        super(driver);
    }

    static void requireTestPhone(String phone) {
        String localAppData = System.getenv("LOCALAPPDATA");
        Properties settings = new Properties();
        if (localAppData != null && !localAppData.isBlank()) {
            Path path = Path.of(localAppData, "KataMobile", "whatsapp-test.properties");
            if (!Files.isRegularFile(path) && !phone.isBlank()) {
                // Primera ejecución en este equipo: se autoriza el celular del Excel y el
                // Android conectado. Para cambiar de número o de celular, borre el archivo.
                try {
                    Files.createDirectories(path.getParent());
                    Files.writeString(path, "phone=" + digits(phone) + System.lineSeparator()
                            + "device.serial=" + DriverManager.deviceSerial() + System.lineSeparator());
                    System.out.println("Configuración de WhatsApp creada: celular " + digits(phone) + ", Android "
                            + DriverManager.deviceSerial() + " (" + path + ").");
                } catch (IOException exception) {
                    throw new IllegalStateException("No se pudo crear la configuración local de WhatsApp.", exception);
                }
            }
            if (Files.isRegularFile(path)) {
                try (var input = Files.newInputStream(path)) {
                    settings.load(input);
                } catch (IOException exception) {
                    throw new IllegalStateException("No se pudo leer la configuración local de WhatsApp.", exception);
                }
            }
        }
        String allowedPhone = settings.getProperty("phone", "");
        String allowedSerial = settings.getProperty("device.serial", "");
        if (allowedPhone.isBlank() || !digits(allowedPhone).equals(digits(phone))
                || allowedSerial.isBlank() || !allowedSerial.equals(DriverManager.deviceSerial())) {
            throw new IllegalStateException("WhatsApp requiere un número y un Android de pruebas autorizados. "
                    + "La configuración se guarda en %LOCALAPPDATA%\\KataMobile\\whatsapp-test.properties.");
        }
    }

    void acceptOnTestPhone(String givenName, String surname) {
        String kataPackage = driver.getCurrentPackage();
        Duration implicitWait = driver.manage().timeouts().getImplicitWaitTimeout();
        try {
            driver.activateApp(PACKAGE);
            driver.manage().timeouts().implicitlyWait(Duration.ZERO);
            WebDriverWait chatWait = new WebDriverWait(driver, Duration.ofSeconds(25));
            chatWait.until(currentDriver -> {
                if (!currentDriver.findElements(CHAT_HEADER).isEmpty()) {
                    return true;
                }
                var rows = currentDriver.findElements(CHAT_ROW);
                if (!rows.isEmpty()) {
                    rows.get(0).click();
                }
                return false;
            });

            String first = givenName.strip().toUpperCase(Locale.ROOT);
            String last = surname.strip().toUpperCase(Locale.ROOT);
            if (first.isBlank() || last.isBlank()) {
                throw new IllegalArgumentException("El nombre y apellido son necesarios para identificar el mensaje de prueba.");
            }
            chatWait.until(currentDriver -> {
                var bottom = currentDriver.findElements(SCROLL_BOTTOM);
                if (!bottom.isEmpty()) {
                    bottom.get(0).click();
                    return null;
                }
                for (var card : currentDriver.findElements(LATEST_TEMPLATE)) {
                    var messages = card.findElements(By.id("com.whatsapp:id/bottom_message"));
                    if (!messages.isEmpty()) {
                        String message = messages.get(0).getText().toUpperCase(Locale.ROOT);
                        if (message.contains(first) && message.contains(last)) {
                            var buttons = card.findElements(ACCEPT);
                            if (!buttons.isEmpty() && buttons.get(0).isDisplayed()) {
                                return buttons.get(0);
                            }
                        }
                    }
                }
                return null;
            }).click();
            chatWait.until(currentDriver -> currentDriver.findElements(FINALIZE).stream()
                    .filter(button -> button.isDisplayed() && button.isEnabled()).findFirst().orElse(null)).click();
        } catch (TimeoutException exception) {
            throw new IllegalStateException("WhatsApp no mostró el chat, la autorización del solicitante o el botón Finalizar.",
                    exception);
        } finally {
            driver.manage().timeouts().implicitlyWait(implicitWait);
            driver.activateApp(kataPackage);
        }
    }

    private static String digits(String value) {
        return value.replaceAll("\\D", "");
    }
}
