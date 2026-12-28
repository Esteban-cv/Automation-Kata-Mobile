package com.kata.automation.pages;

import java.time.Duration;
import java.util.Locale;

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
    // La tarjeta es más alta que la pantalla: al bajar al final del chat su encabezado (el PDF)
    // queda fuera de la vista y no aparece en el árbol, por eso se identifica por el texto y el botón.
    // WhatsApp deja el botón "Si" clickable aun después de responder; una tarjeta ya respondida
    // tiene después nuestra respuesta (message_text), y así se descarta.
    private static final By LATEST_TEMPLATE = By.xpath("(//*[@resource-id='com.whatsapp:id/template_message'])[last()]"
            + "[not(following::*[@resource-id='com.whatsapp:id/message_text'])]");
    private static final By ACCEPT = By.xpath(".//*[@resource-id='com.whatsapp:id/template_message_button_1'"
            + " and @clickable='true'][.//*[@resource-id='com.whatsapp:id/template_button_text' and @text='Si']]");
    // Un Finalizar viejo queda antes de la tarjeta nueva; solo vale el que no tiene tarjetas después.
    private static final By FINALIZE = By.xpath("(//*[@resource-id='com.whatsapp:id/button_container'"
            + " and @clickable='true'][.//*[@resource-id='com.whatsapp:id/button_content' and @text='Finalizar']]"
            + "[not(following::*[@resource-id='com.whatsapp:id/template_message'])])[last()]");

    WhatsAppAuthorizationPage(AndroidDriver driver) {
        super(driver);
    }

    /**
     * El celular de la solicitud sale del Excel. Antes de enviar la autorización se exige que sea
     * el WhatsApp de pruebas de config/robot.properties y que el robot corra en ese Android
     * (device.name): el robot solo puede responder en ese celular, y otro número sería el de una
     * persona real que recibiría el mensaje del banco.
     */
    static void requireTestPhone(String phone) {
        String allowedPhone = digits(DriverManager.configuration("whatsapp.test.phone", ""));
        if (allowedPhone.isBlank()) {
            throw new IllegalStateException("Falta el celular de WhatsApp de pruebas: agregue "
                    + "whatsapp.test.phone=<celular> en config/robot.properties.");
        }
        if (!allowedPhone.equals(digits(phone))) {
            throw new IllegalStateException("El celular del Excel (" + digits(phone) + ") no es el WhatsApp de pruebas "
                    + "(whatsapp.test.phone=" + allowedPhone + " en config/robot.properties). "
                    + "No se envía la autorización para no escribirle a otra persona.");
        }
        String allowedSerial = DriverManager.configuration("device.name", "");
        if (!allowedSerial.equals(DriverManager.deviceSerial())) {
            throw new IllegalStateException("La autorización por WhatsApp solo se responde en el Android de "
                    + "config/robot.properties (device.name=" + allowedSerial + "), pero el robot está en "
                    + DriverManager.deviceSerial() + ".");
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
