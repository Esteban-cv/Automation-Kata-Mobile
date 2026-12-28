package com.kata.automation.pages;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

import org.openqa.selenium.By;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.Rectangle;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriverException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.interactions.Pause;
import org.openqa.selenium.interactions.PointerInput;
import org.openqa.selenium.interactions.Sequence;
import org.openqa.selenium.remote.RemoteWebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import com.kata.automation.utils.EvidenceStorage;
import com.kata.automation.utils.ExecutionLog;

import io.appium.java_client.AppiumBy;
import io.appium.java_client.android.AndroidDriver;

/**
 * Clase base para las paginas de la aplicacion movil.
 *
 * <p>
 * Contiene operaciones comunes de Appium que pueden reutilizar las paginas
 * concretas mediante herencia. Una pagina nueva debe extender esta clase y
 * llamar a {@code super(driver)} desde su constructor.
 * </p>
 */
public class BasePage {
    protected AndroidDriver driver;
    protected WebDriverWait wait;

    /**
     * Meses en español escritos a mano: el Java que va dentro del instalador puede no traer los
     * datos de idioma (módulo jdk.localedata) y entonces DateTimeFormatter solo entiende inglés.
     * Así el calendario funciona igual desde el IDE y desde la app empaquetada.
     */
    private static final String[] SPANISH_MONTHS = { "enero", "febrero", "marzo", "abril", "mayo", "junio",
            "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre" };
    /** Descripción de un día del calendario, p. ej. "21 diciembre 2004" (acepta "de" y "setiembre"). */
    private static final java.util.regex.Pattern CALENDAR_DAY_DESCRIPTION = java.util.regex.Pattern.compile(
            "(\\d{1,2})\\s+(?:de\\s+)?([a-záéíóú]+)\\.?\\s+(?:de\\s+)?(\\d{4})");
    /** Una etiqueta que termina por debajo del 70% del alto deja poco espacio para su control. */
    private static final double LOWER_ZONE_THRESHOLD = 0.70;
    /** Mismo ajuste que se aplicaba antes siempre tras encontrar una etiqueta. */
    private static final double LABEL_NUDGE_PERCENT = 0.12;

    private Dimension screenSize;

    /** Inicializa el driver y una espera explicita de hasta 45 segundos. */
    public BasePage(AndroidDriver driver) {
        this.driver = driver;
        this.wait = new WebDriverWait(driver, Duration.ofSeconds(50));
        this.wait = new WebDriverWait(driver, Duration.ofSeconds(50));
    }

    /**
     * Convierte un texto en un literal XPath seguro. Los textos de la app pueden traer
     * comillas dobles (ej. el "Green Card") o simples; meterlos tal cual dentro de la
     * XPath la rompía ("InvalidSelectorException").
     */
    protected static String xpathLiteral(String text) {
        String value = text == null ? "" : text;
        if (!value.contains("\"")) {
            return "\"" + value + "\"";
        }
        if (!value.contains("'")) {
            return "'" + value + "'";
        }
        StringBuilder concat = new StringBuilder("concat(");
        String[] parts = value.split("\"", -1);
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) {
                concat.append(", '\"', ");
            }
            concat.append("\"").append(parts[i]).append("\"");
        }
        return concat.append(")").toString();
    }

    /** Pausa el hilo durante la cantidad de milisegundos indicada. */
    protected void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Indica si el elemento aparece dentro del tiempo dado, sin lanzar excepción.
     * Sirve para pasos que solo existen en algunos formularios o versiones de la app.
     */
    protected boolean isPresentWithin(By locator, Duration timeout) {
        driver.manage().timeouts().implicitlyWait(Duration.ZERO);
        try {
            new WebDriverWait(driver, timeout).until(ExpectedConditions.presenceOfElementLocated(locator));
            return true;
        } catch (TimeoutException e) {
            return false;
        } finally {
            driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(30));
        }
    }

    /** Espera hasta que un elemento sea visible. */
    protected void waitForVisibility(By locator) {
        wait.until(ExpectedConditions.visibilityOfElementLocated(locator));
    }

    /** Desplaza la pantalla hacia arriba usando una distancia fija en pixeles. */
    protected void scrollDownPixels(int pixels) {
        org.openqa.selenium.Dimension size = driver.manage().window().getSize();
        int startX = size.width / 2;
        int startY = (int) (size.height * 0.70); // Inicia desde el 70% de la pantalla hacia abajo
        int endY = startY - pixels;

        // Evita que el swipe se salga de la pantalla
        endY = Math.max(10, endY);

        PointerInput finger = new PointerInput(PointerInput.Kind.TOUCH, "finger");
        Sequence swipe = new Sequence(finger, 1);
        swipe.addAction(finger.createPointerMove(Duration.ZERO, PointerInput.Origin.viewport(), startX, startY));
        swipe.addAction(finger.createPointerDown(PointerInput.MouseButton.LEFT.asArg()));
        swipe.addAction(new Pause(finger, Duration.ofMillis(100)));
        swipe.addAction(finger.createPointerMove(Duration.ofMillis(250), PointerInput.Origin.viewport(), startX, endY));
        swipe.addAction(finger.createPointerUp(PointerInput.MouseButton.LEFT.asArg()));

        driver.perform(Arrays.asList(swipe));
    }

    /** Desplaza la pantalla hacia abajo usando una distancia fija en pixeles. */
    protected void scrollUpPixels(int pixels) {
        org.openqa.selenium.Dimension size = driver.manage().window().getSize();
        int startX = size.width / 2;
        int startY = (int) (size.height * 0.40); // Inicia desde el 40% de la pantalla hacia arriba
        int endY = startY + pixels;

        // Evita que el swipe se salga de la pantalla
        endY = Math.min(size.height - 10, endY);

        PointerInput finger = new PointerInput(PointerInput.Kind.TOUCH, "finger");
        Sequence swipe = new Sequence(finger, 1);
        swipe.addAction(finger.createPointerMove(Duration.ZERO, PointerInput.Origin.viewport(), startX, startY));
        swipe.addAction(finger.createPointerDown(PointerInput.MouseButton.LEFT.asArg()));
        swipe.addAction(new Pause(finger, Duration.ofMillis(100)));
        swipe.addAction(finger.createPointerMove(Duration.ofMillis(250), PointerInput.Origin.viewport(), startX, endY));
        swipe.addAction(finger.createPointerUp(PointerInput.MouseButton.LEFT.asArg()));

        driver.perform(Arrays.asList(swipe));
    }

    /** Desplaza la pantalla usando un porcentaje de su alto como distancia. */
    protected void scrollDownPercent(double percentAmount) {
        Dimension size = driver.manage().window().getSize();
        int startX = size.width / 2;
        int startY = (int) (size.height * 0.50);
        int endY = startY - (int) (size.height * percentAmount);
        endY = Math.max(10, Math.min(size.height - 10, endY));

        PointerInput finger = new PointerInput(PointerInput.Kind.TOUCH, "finger");
        Sequence swipe = new Sequence(finger, 1);

        swipe.addAction(finger.createPointerMove(Duration.ZERO, PointerInput.Origin.viewport(), startX, startY));
        swipe.addAction(finger.createPointerDown(PointerInput.MouseButton.LEFT.asArg()));
        swipe.addAction(new Pause(finger, Duration.ofMillis(150)));
        swipe.addAction(finger.createPointerMove(Duration.ofMillis(350), PointerInput.Origin.viewport(), startX, endY));
        swipe.addAction(finger.createPointerUp(PointerInput.MouseButton.LEFT.asArg()));

        driver.perform(Arrays.asList(swipe));
    }

    /**
     * Elige una opción de un desplegable ya abierto, haciendo scroll dentro de la lista
     * si hace falta. Baja hasta el final (cuando la pantalla deja de cambiar) y, si no la
     * encontró, sube hasta el inicio: así sirve aunque la lista abra a mitad de camino o
     * tenga cientos de opciones (países, profesiones, actividades económicas).
     */
    /** Textos vistos en la última lista recorrida (para el mensaje de error). */
    private final java.util.Set<String> seenOptions = new java.util.LinkedHashSet<>();

    protected void selectDropdownOption(String option) {
        By locator = By.xpath("//*[normalize-space(@text)=" + xpathLiteral(option.trim()) + "]");
        // Primero se espera a que la lista termine de abrir: la opción casi siempre está
        // a la vista (ej. COLOMBIA es la primera) y se elige sin hacer scroll. Sin esta
        // espera la lista aún no existía y el robot se ponía a hacer scroll de más.
        driver.manage().timeouts().implicitlyWait(Duration.ZERO);
        try {
            try {
                WebElement visible = new WebDriverWait(driver, Duration.ofSeconds(5), Duration.ofMillis(250))
                        .until(ExpectedConditions.visibilityOfElementLocated(locator));
                if (isFullyInViewport(visible)) {
                    visible.click();
                    return;
                }
            } catch (TimeoutException notVisibleYet) {
                // no está a la vista: se busca con scroll
            }
            seenOptions.clear();
            for (double step : new double[] { 0.30, -0.30 }) {
                String previous = "";
                for (int i = 0; i < 120; i++) {
                    for (WebElement element : driver.findElements(locator)) {
                        if (element.isDisplayed() && isFullyInViewport(element)) {
                            try {
                                element.click();
                            } catch (WebDriverException clickError) {
                                driver.executeScript("mobile: clickGesture",
                                        Map.of("elementId", ((RemoteWebElement) element).getId()));
                            }
                            return;
                        }
                    }
                    String source = driver.getPageSource();
                    java.util.regex.Matcher seen = java.util.regex.Pattern
                            .compile("<android\\.widget\\.TextView [^>]*?text=\"([^\"]+)\"").matcher(source);
                    while (seen.find()) {
                        seenOptions.add(seen.group(1));
                    }
                    if (source.equals(previous)) {
                        break; // llegó al extremo de la lista
                    }
                    previous = source;
                    scrollListWithoutFling(step > 0);
                    sleep(300);
                }
            }
        } finally {
            driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(45));
        }
        throw new IllegalStateException("La opción '" + option + "' no existe en la lista desplegable. "
                + "Revise que el valor del Excel esté escrito tal como aparece en la app. Opciones vistas: "
                + seenOptions);
    }

    /**
     * Desplaza una lista despacio y sostiene el dedo antes de soltar, para que no quede
     * "lanzada" (fling): con el swipe rápido la lista de profesiones pasaba de largo
     * decenas de opciones entre una revisión y otra y nunca encontraba la buscada.
     */
    private void scrollListWithoutFling(boolean down) {
        // Se desplaza DENTRO de la lista abierta: tocar fuera de ella la cierra (las listas
        // cortas, como Grupo étnico, se abren como una ventana pequeña sobre el campo).
        Dimension size = screenSize();
        int x = size.width / 2;
        int top = (int) (size.height * 0.40);
        int bottom = (int) (size.height * 0.70);
        List<WebElement> lists = driver.findElements(By.xpath("//*[@scrollable='true']"));
        if (!lists.isEmpty()) {
            Rectangle area = lists.get(0).getRect();
            x = area.getX() + area.getWidth() / 2;
            top = area.getY() + (int) (area.getHeight() * 0.20);
            bottom = area.getY() + (int) (area.getHeight() * 0.80);
        }
        PointerInput finger = new PointerInput(PointerInput.Kind.TOUCH, "finger");
        Sequence swipe = new Sequence(finger, 1);
        swipe.addAction(finger.createPointerMove(Duration.ZERO, PointerInput.Origin.viewport(), x, down ? bottom : top));
        swipe.addAction(finger.createPointerDown(PointerInput.MouseButton.LEFT.asArg()));
        swipe.addAction(new Pause(finger, Duration.ofMillis(150)));
        swipe.addAction(finger.createPointerMove(Duration.ofMillis(800), PointerInput.Origin.viewport(), x, down ? top : bottom));
        swipe.addAction(new Pause(finger, Duration.ofMillis(300)));
        swipe.addAction(finger.createPointerUp(PointerInput.MouseButton.LEFT.asArg()));
        driver.perform(Arrays.asList(swipe));
    }

    /** Busca un texto realizando scroll y deja el elemento listo para usarlo. */
    protected void scrollToTextAndClick(String text) {
        By locator = By.xpath("//*[normalize-space(@text)=" + xpathLiteral(text)
            + " or normalize-space(@content-desc)=" + xpathLiteral(text) + "]");
        int maxScrolls = 50;
        driver.manage().timeouts().implicitlyWait(Duration.ofMillis(500));

        try {
            for (int i = 0; i < maxScrolls; i++) {
                for (WebElement element : driver.findElements(locator)) {
                    if (element.isDisplayed() && isFullyInViewport(element)) {
                        clickSafely(locator);
                        return;
                    }
                }
                scrollDownPercent(0.25);
                sleep(250);
            }
        } finally {
            driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(30));
        }

        throw new RuntimeException("No se encontró el texto '" + text + "' tras " + maxScrolls + " scrolls.");
    }

    /** Busca un texto con el salto de scroll predeterminado del 20 por ciento. */
    protected void scrollToText(String text) {
        scrollToText(text, 0.20);
    }

    /** Busca un texto realizando scroll con el porcentaje indicado por intento. */
    protected void scrollToText(String text, double jumpPercent) {
        By locator = By.xpath("//android.widget.TextView[contains(@text, " + xpathLiteral(text) + ")]");
        driver.manage().timeouts().implicitlyWait(Duration.ofMillis(500));

        for (int i = 0; i < 8; i++) {
            try {
                WebElement label = driver.findElement(locator);
                if (label.isDisplayed()) {
                    // El control del campo va debajo de su etiqueta: solo se ajusta la
                    // pantalla cuando la etiqueta quedó en la zona baja y ese control
                    // podría quedar cortado. Si ya está arriba, el scroll extra sobra.
                    if (isInLowerZone(label)) {
                        scrollDownPercent(LABEL_NUDGE_PERCENT);
                    }
                    driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(30));
                    return;
                }
            } catch (Exception e) {
                scrollDownPercent(jumpPercent);
            }
        }
        driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(30));
        throw new RuntimeException("No se encontró el texto '" + text + "' tras 8 scrolls.");
    }

    /** Indica si el borde inferior del elemento está por debajo del umbral de la pantalla. */
    private boolean isInLowerZone(WebElement element) {
        org.openqa.selenium.Rectangle rect = element.getRect();
        int screenHeight = screenSize().getHeight();
        return rect.getY() + rect.getHeight() > screenHeight * LOWER_ZONE_THRESHOLD;
    }

    /** El tamaño de pantalla no cambia durante la sesión; se consulta una sola vez por página. */
    private Dimension screenSize() {
        if (screenSize == null) {
            screenSize = driver.manage().window().getSize();
        }
        return screenSize;
    }

    /**
     * Crea un localizador XPath para un TextView cuyo texto coincide exactamente.
     */
    protected By byVisibleText(String text) {
        return By.xpath("//android.widget.TextView[@text=" + xpathLiteral(text) + "]");
    }

    /** Hace clic usando el mecanismo de reintentos de {@link #clickSafely(By)}. */
    protected void click(By locator) {
        clickSafely(locator);
    }

    /** Abre un dropdown de Jetpack Compose con hasta tres intentos. */
    protected void clickComposeDropdown(By locator) {
        int maxAttempts = 3;
        Exception lastError = null;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                WebElement element = wait.until(ExpectedConditions.visibilityOfElementLocated(locator));
                element.click();
                return;
            } catch (Exception e) {
                lastError = e;
                sleep(400);
            }
        }
        throw new RuntimeException("No se pudo abrir el dropdown " + locator + " tras " + maxAttempts + " intentos.",
                lastError);
    }

    /**
     * Simula un toque físico real en el centro del elemento usando gestos nativos de Android.
     * Ideal para evadir los clics fantasmas de Jetpack Compose.
     */
    protected void forceClick(By locator) {
        WebElement element = wait.until(ExpectedConditions.visibilityOfElementLocated(locator));
        driver.executeScript("mobile: clickGesture", java.util.Map.of(
                "elementId", ((org.openqa.selenium.remote.RemoteWebElement) element).getId()
        ));
    }

    /** Limpia un campo y escribe el texto cuando el elemento es interactuable. */
    protected void type(By locator, String text) {
        String value = text == null ? "" : text.trim();

        try {
            WebElement element = wait.until(ExpectedConditions.elementToBeClickable(locator));
            element.clear();
            element.sendKeys(value);
        } catch (Exception e) {
            throw new RuntimeException("No se pudo escribir '" + value + "' en " + locator, e);
        }
    }

    /** Fecha (dd/MM/aaaa) que muestra el campo debajo de la etiqueta, o null si no se puede leer. */
    protected LocalDate dateShownBelow(String label) {
        List<WebElement> found = findNow(By.xpath("//android.widget.TextView[@text=" + xpathLiteral(label)
                + "]/following::*[string-length(normalize-space(@text))=10 and substring(@text,3,1)='/'][1]"));
        if (found.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(found.get(0).getText().trim(), DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        } catch (java.time.format.DateTimeParseException exception) {
            return null;
        }
    }

    /**
     * Kata no deja desembolsar en una fecha pasada: el calendario no la escoge y el campo se
     * queda en hoy. Se usa hoy para que la primera cuota se calcule desde la fecha real.
     */
    protected static LocalDate disbursementNotBeforeToday(LocalDate requested) {
        LocalDate today = LocalDate.now();
        if (requested.isBefore(today)) {
            System.out.println("ℹ️ La fecha de desembolso del Excel (" + requested + ") ya pasó; se usa hoy (" + today + ").");
            return today;
        }
        return requested;
    }

    /**
     * Desembolso que quedó en la app. Si no coincide con el pedido (el calendario no lo dejó
     * escoger), la primera cuota se calcula desde el que se ve, que es el que valida Kata.
     */
    protected LocalDate disbursementShown(LocalDate requested) {
        LocalDate shown = dateShownBelow("Fecha de desembolso");
        if (shown != null && !shown.equals(requested)) {
            System.out.println("ℹ️ Kata dejó el desembolso en " + shown + " (se pidió " + requested
                    + "); la primera cuota se calcula desde " + shown + ".");
            return shown;
        }
        return requested;
    }

    /** Selecciona una fecha completa en el calendario nativo de Android. */
    protected void selectDateInCalendar(int day, int month, int year) {
        LocalDate targetDate = LocalDate.of(year, month, day);
        long started = System.currentTimeMillis();

        int startYear = readSelectedYearBeforeOpening(); // se lee ANTES de abrir el picker
        if (year != startYear) {
            clickSafely(By.id("android:id/date_picker_header_year"));
            selectYearInPicker(year, startYear);
        }
        navigateToMonth(YearMonth.of(year, month));

        String dayAccessibilityId = String.format("%02d %s %d", targetDate.getDayOfMonth(),
                SPANISH_MONTHS[targetDate.getMonthValue() - 1], targetDate.getYear());
        clickSafely(AppiumBy.accessibilityId(dayAccessibilityId));
        clickSafely(By.xpath(
                "//android.widget.FrameLayout[@resource-id=\"android:id/content\"]/android.view.ViewGroup/android.view.View/android.view.View/android.view.View/android.view.View[2]/android.widget.Button"));
        System.out.println("📅 Fecha " + targetDate + " seleccionada en "
                + (System.currentTimeMillis() - started) + " ms");
    }

    private int readSelectedYearBeforeOpening() {
        try {
            String headerText = driver.findElement(By.id("android:id/date_picker_header_year")).getText();
            return Integer.parseInt(headerText.trim());
        } catch (Exception e) {
            System.out.println("⚠️ No se pudo leer el año inicial del header, usando el año actual como referencia.");
            return LocalDate.now().getYear();
        }
    }

    private void selectYearInPicker(int year, int startYear) {
        By yearList = By.id("android:id/date_picker_year_picker");
        By visibleYears = By.xpath("//*[@resource-id=\"android:id/date_picker_year_picker\"]"
                + "/*[@resource-id=\"android:id/text1\"]");
        By yearLocator = AppiumBy.androidUIAutomator(
                "new UiSelector().resourceId(\"android:id/text1\").text(\"" + year + "\")");
        int maxSteps = 40;

        // Espera a que la lista de años termine de aparecer (animación tras tocar el encabezado).
        String listId = ((RemoteWebElement) wait.until(
                ExpectedConditions.visibilityOfElementLocated(yearList))).getId();

        // Sin espera implícita: cada búsqueda responde de inmediato. El avance se mide
        // comparando el primer año visible, porque el booleano de scrollGesture no es
        // confiable en este ListView (devuelve false aunque sí se haya desplazado).
        driver.manage().timeouts().implicitlyWait(Duration.ZERO);
        try {
            int previousFirstYear = Integer.MIN_VALUE;
            int stuckSteps = 0;

            for (int i = 0; i < maxSteps; i++) {
                List<WebElement> matches = driver.findElements(yearLocator);
                if (!matches.isEmpty() && matches.get(0).isDisplayed()) {
                    matches.get(0).click();
                    return;
                }

                int[] range = readVisibleYearRange(visibleYears);
                if (range == null) {
                    sleep(150);
                    continue;
                }
                if (range[0] == previousFirstYear && ++stuckSteps >= 2) {
                    throw new IllegalStateException("El picker dejó de moverse buscando el año " + year
                            + " (visibles " + range[0] + "-" + range[1] + ", arrancó en " + startYear + ").");
                }
                if (range[0] != previousFirstYear) {
                    stuckSteps = 0;
                }
                previousFirstYear = range[0];

                driver.executeScript("mobile: scrollGesture", Map.of(
                        "elementId", listId,
                        "direction", year < range[0] ? "up" : "down",
                        "percent", 0.9));
            }
        } finally {
            driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(45));
        }
        throw new IllegalStateException("No se encontró el año " + year + " tras " + maxSteps + " pasos.");
    }

    /** Devuelve {primer, último} año visible en la lista, o null si aún no se puede leer. */
    private int[] readVisibleYearRange(By visibleYears) {
        List<WebElement> items = driver.findElements(visibleYears);
        if (items.isEmpty()) {
            return null;
        }
        try {
            return new int[] {
                    Integer.parseInt(items.get(0).getText().trim()),
                    Integer.parseInt(items.get(items.size() - 1).getText().trim()) };
        } catch (RuntimeException exception) {
            return null;
        }
    }

    /**
     * Calcula cuántos meses faltan y toca el botón de navegación esa cantidad de
     * veces seguidas; luego verifica y corrige si alguna animación se tragó un toque.
     */
    private void navigateToMonth(YearMonth targetYearMonth) {
        int maxRounds = 3;
        By anyDayCell = By.xpath(
                "//android.view.View[@resource-id=\"android:id/month_view\"]/android.view.View[@content-desc]");

        driver.manage().timeouts().implicitlyWait(Duration.ZERO);
        try {
            for (int round = 0; round < maxRounds; round++) {
                YearMonth currentYearMonth = readSettledMonth(anyDayCell);
                long monthsToMove = ChronoUnit.MONTHS.between(currentYearMonth, targetYearMonth);
                if (monthsToMove == 0) {
                    return;
                }

                WebElement navigationButton = wait.until(ExpectedConditions.visibilityOfElementLocated(
                        AppiumBy.accessibilityId(monthsToMove < 0 ? "Mes anterior" : "Mes siguiente")));
                Rectangle bounds = navigationButton.getRect();
                Map<String, Object> tapAtButton = Map.of(
                        "x", bounds.getX() + bounds.getWidth() / 2,
                        "y", bounds.getY() + bounds.getHeight() / 2);
                for (long tap = 0; tap < Math.abs(monthsToMove); tap++) {
                    driver.executeScript("mobile: clickGesture", tapAtButton);
                    sleep(120);
                }
            }
            if (targetYearMonth.equals(readSettledMonth(anyDayCell))) {
                return;
            }
        } finally {
            driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(45));
        }
        throw new IllegalStateException("No se pudo llegar al mes/año objetivo: " + targetYearMonth);
    }

    /** Lee el mes visible cuando dos lecturas seguidas coinciden (fin de la animación). */
    private YearMonth readSettledMonth(By anyDayCell) {
        YearMonth previous = null;
        for (int attempt = 0; attempt < 20; attempt++) {
            YearMonth current = readCurrentMonthFromCalendar(anyDayCell);
            if (current != null && current.equals(previous)) {
                return current;
            }
            previous = current;
            sleep(150);
        }
        if (previous == null) {
            throw new IllegalStateException("No se pudo leer el mes visible del calendario.");
        }
        return previous;
    }

    private YearMonth readCurrentMonthFromCalendar(By anyDayCell) {
        List<WebElement> dayCells = driver.findElements(anyDayCell);
        for (WebElement cell : dayCells) {
            String desc;
            try {
                desc = cell.getAttribute("content-desc");
            } catch (StaleElementReferenceException exception) {
                return null; // el calendario se redibujó (animación): se vuelve a leer en el siguiente intento
            }
            YearMonth month = parseCalendarMonth(desc);
            if (month != null) {
                return month;
            }
        }
        return null; // ninguna celda legible todavía
    }

    /** Convierte "21 diciembre 2004" (o "21 de diciembre de 2004") en 2004-12; null si no se entiende. */
    static YearMonth parseCalendarMonth(String description) {
        if (description == null || description.isBlank()) {
            return null;
        }
        java.util.regex.Matcher matcher = CALENDAR_DAY_DESCRIPTION.matcher(description.toLowerCase(Locale.ROOT).trim());
        if (!matcher.find()) {
            return null;
        }
        String monthName = "setiembre".equals(matcher.group(2)) ? "septiembre" : matcher.group(2);
        for (int index = 0; index < SPANISH_MONTHS.length; index++) {
            if (SPANISH_MONTHS[index].equals(monthName)
                    || (monthName.length() >= 3 && SPANISH_MONTHS[index].startsWith(monthName))) {
                return YearMonth.of(Integer.parseInt(matcher.group(3)), index + 1);
            }
        }
        return null;
    }

    /** Responde una pregunta de tipo SI/NO identificando su texto. */
    protected void answerQuestion(String questionText, String decision) {
        String optionText = "SI".equalsIgnoreCase(decision) ? "Si" : "No";
        // Se usan comillas simples (') para envolver las variables en lugar de (\" )
        By dynamicLocator = By.xpath("//android.widget.TextView[normalize-space(@text)=" + xpathLiteral(questionText.trim())
                + "]/following::android.widget.TextView[normalize-space(@text)=" + xpathLiteral(optionText) + "][1]");
        // Por "following" (la opción Si/No más cercana debajo de la pregunta) y no por el
        // contenedor padre: en algunos formularios (p. ej. el del codeudor) el padre agrupa
        // varias preguntas y se marcaba la opción de otra.

        int maxAttempts = 3;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            scrollToText(questionText, 0.20);
            clickSafely(dynamicLocator);
            sleep(400);

            // Verifica que el radio de la opción quedó marcado. Tocar el texto no siempre lo
            // marca (pasó con "¿Tiene garantía real?" en microcrédito): se toca el radio.
            By radio = By.xpath("(//android.widget.TextView[normalize-space(@text)=" + xpathLiteral(questionText.trim())
                    + "]/following::android.widget.TextView[normalize-space(@text)=" + xpathLiteral(optionText)
                    + "][1]/following::android.widget.RadioButton)[1]");
            List<WebElement> radios = findNow(radio);
            if (radios.isEmpty() || "true".equals(radios.get(0).getAttribute("checked"))) {
                return;
            }
            if ("false".equals(radios.get(0).getAttribute("enabled"))) {
                System.out.println("ℹ️ La pregunta '" + questionText + "' está bloqueada: la decide la app.");
                return;
            }
            radios.get(0).click();
            sleep(400);
            radios = findNow(radio);
            if (!radios.isEmpty() && "true".equals(radios.get(0).getAttribute("checked"))) {
                return;
            }
            System.out.println("⚠️ Reintentando pregunta '" + questionText + "' (intento " + attempt + ")");
        }
    }

    /**
     * Espera a que un elemento deje de moverse (fin de animación/inercia de scroll)
     * antes de retornarlo.
     */
    protected WebElement waitForStableElement(By locator, int maxChecks) {
        WebElement element = wait.until(ExpectedConditions.visibilityOfElementLocated(locator));
        Rectangle previousRect = element.getRect();

        for (int i = 0; i < maxChecks; i++) {
            sleep(120); // ventana corta para detectar si sigue en inercia
            Rectangle currentRect;
            try {
                // Se relee la posición del mismo elemento: evita una búsqueda completa por cada chequeo.
                currentRect = element.getRect();
            } catch (StaleElementReferenceException e) {
                // La pantalla redibujó el nodo; se localiza de nuevo y se sigue comparando.
                element = wait.until(ExpectedConditions.visibilityOfElementLocated(locator));
                currentRect = element.getRect();
            }

            if (currentRect.equals(previousRect)) {
                return element; // dos lecturas iguales seguidas = ya se asentó
            }
            previousRect = currentRect;
        }
        return element; // no se estabilizó del todo, pero devolvemos la última lectura
    }

    /** Hace clic y usa un toque nativo sobre el mismo elemento si el clic WebDriver falla. */
    protected void clickSafely(By locator) {
        int maxAttempts = 5;
        Exception lastError = null;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                WebElement element = waitForStableElement(locator, 3);
                try {
                    element.click();
                } catch (WebDriverException clickError) {
                    driver.executeScript("mobile: clickGesture", Map.of(
                            "elementId", ((RemoteWebElement) element).getId()));
                }
                return;
            } catch (Exception e) {
                lastError = e;
                sleep(400);
            }
        }
        throw new RuntimeException("No se pudo hacer click en " + locator + " tras " + maxAttempts + " intentos.",
                lastError);
    }

    /**
     * Guarda una captura dentro de la carpeta del caso activo, manteniendo las
     * capturas de pantalla separadas de los diagnósticos de error.
     */
    protected void takeEvidence(String orderIdentifier, String stepName) {
        try {
            String caseId = System.getProperty("kata.current.case.id", orderIdentifier);
            java.nio.file.Path folder = EvidenceStorage.caseDirectory(caseId)
                    .resolve("pantallas");
            Files.createDirectories(folder);

            int evidenceNumber;
            try (Stream<Path> files = Files.list(folder)) {
                evidenceNumber = (int) files
                        .filter(Files::isRegularFile)
                        .filter(path -> path.getFileName().toString().endsWith(".png"))
                        .count() + 1;
            }

            File srcFile = ((TakesScreenshot) driver).getScreenshotAs(OutputType.FILE);
            String cleanStepName = stepName.replaceFirst("^\\d+_", "");
                Path destination = folder.resolve(String.format("%02d_%s_%d.png",
                    evidenceNumber, cleanStepName, System.currentTimeMillis()));
                Files.copy(srcFile.toPath(), destination);
        } catch (IOException e) {
            ExecutionLog.error("Error al guardar la evidencia", e);
        }
    }

    /** Indica si el elemento completo esta dentro de los limites visibles. */
    protected boolean isFullyInViewport(WebElement element) {
        org.openqa.selenium.Rectangle rect = element.getRect();
        org.openqa.selenium.Dimension screen = driver.manage().window().getSize();
        return rect.getY() >= 0 && (rect.getY() + rect.getHeight()) <= screen.getHeight();
    }

    /**
     * Busca un texto ancla, ajusta la posicion y hace clic en el elemento objetivo.
     */
    protected void scrollAndClickReliable(String anchorText, By targetLocator, double jumpPercent) {
        int maxAttempts = 3;
        Exception lastError = null;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                scrollToText(anchorText, jumpPercent);
                WebElement target = wait.until(ExpectedConditions.visibilityOfElementLocated(targetLocator));

                if (!isFullyInViewport(target)) {
                    scrollDownPercent(-0.08);
                }

                // Usa el clic normal y, si falla por Compose/layout, el fallback nativo.
                clickSafely(targetLocator);
                return;
            } catch (Exception e) {
                lastError = e;
                sleep(400);
            }
        }
        throw new RuntimeException("No se pudo hacer click en " + targetLocator + " tras " + maxAttempts + " intentos.",
                lastError);
    }

    /** Fragmentos (en minúscula) de los mensajes que puede mostrar "Consultar cliente". */
    private static final List<String> CONSULTATION_MESSAGES = List.of(
            "consulta exitosa", "mora mayor", "mora menor", "registrado en listas",
            "no exitoso", "cliente nuevo", "renovado");

    /**
     * Lee el mensaje que muestra la consulta del cliente. Devuelve todos los textos que
     * coinciden, unidos, porque el tipo de cliente (nuevo/renovado) o la mora menor
     * pueden venir en una línea distinta a "Consulta exitosa".
     */
    public String getAlertMessageText() {
        try {
            String uppercase = "ABCDEFGHIJKLMNOPQRSTUVWXYZÁÉÍÓÚÜ";
            String lowercase = "abcdefghijklmnopqrstuvwxyzáéíóúü";
            StringBuilder condition = new StringBuilder();
            for (String message : CONSULTATION_MESSAGES) {
                if (condition.length() > 0) {
                    condition.append(" or ");
                }
                condition.append("contains(translate(@text, '").append(uppercase).append("', '")
                        .append(lowercase).append("'), '").append(message).append("')");
            }
            By alertLocator = By.xpath("//android.widget.TextView[" + condition + "]");
            wait.until(ExpectedConditions.visibilityOfElementLocated(alertLocator));
            StringBuilder text = new StringBuilder();
            for (WebElement element : driver.findElements(alertLocator)) {
                text.append(text.length() > 0 ? " | " : "").append(element.getText());
            }
            return text.toString();
        } catch (Exception e) {
            ExecutionLog.error("No se pudo leer el mensaje de consulta", e);
            return "DESCONOCIDO";
        }
    }

    // Cambia la densidad de pantalla (ej: bajar de 450 a 380 para que quepa más
    // contenido)
    public void setScreenDensity(int densityDpi) {
        try {
            driver.executeScript("mobile: shell", Map.of("command", "wm density " + densityDpi));
        } catch (Exception e) {
            ExecutionLog.error("No se pudo cambiar la densidad de pantalla", e);
        }
    }

    // Restaura la densidad original del dispositivo al terminar la prueba
    public void resetScreenDensity() {
        try {
            driver.executeScript("mobile: shell", Map.of("command", "wm density reset"));
        } catch (Exception e) {
            ExecutionLog.error("No se pudo restablecer la densidad", e);
        }
    }

    /**
     * Cualquier mensaje de la app con botón ACEPTAR que NO sea una falla temporal del servicio
     * (esas se reintentan). Tras "Procesar decisión", si no salió el mensaje de éxito, este
     * diálogo es un rechazo de negocio (listas, criterios de microempresario, motor, etc.):
     * no se espera ni se reintenta.
     */
    protected static final By BUSINESS_REJECTION_DIALOG = By.xpath(
            "//android.widget.TextView[@text='ACEPTAR' and not(//*[contains(@text, 'generó el error')"
                    + " or contains(@text, 'RSE0') or contains(@text, 'iempo de espera')"
                    + " or contains(@text, 'iempo excedido') or contains(@text, 'timeout')"
                    + " or contains(@text, 'Actualización exitosa') or contains(@text, 'procesamiento exitoso')"
                    + " or contains(@text, 'Orden guardada exitosamente') or contains(@text, 'Decisión procesada')])]");

    /** Texto del mensaje en pantalla (todas las líneas menos el botón), para el error y la evidencia. */
    protected String visibleDialogText() {
        StringBuilder text = new StringBuilder();
        for (WebElement element : findNow(By.xpath("//android.widget.TextView"))) {
            String value = element.getText();
            if (value != null && !value.isBlank() && !"ACEPTAR".equals(value.trim())) {
                text.append(text.length() > 0 ? " " : "").append(value.trim());
            }
        }
        return text.toString();
    }

    /** Diálogo "Campos requeridos": la app no deja ejecutar la acción hasta llenarlos. */
    private static final By REQUIRED_FIELDS_DIALOG = By.xpath(
            "//android.widget.TextView[@text='Campos requeridos']");

    /** Diálogo de falla del servicio del banco (BadGateway, InternalServerError, etc.). */
    private static final By SERVICE_ERROR_DIALOG = By.xpath(
            "//android.widget.TextView[contains(@text, 'generó el error') or contains(@text, 'RSE0')]");

    /** Avisos rápidos (toast) de Android con errores de tiempo de espera o del servicio. */
    private static final By ERROR_TOAST = By.xpath("//android.widget.Toast["
            + "contains(@text, 'tiempo') or contains(@text, 'Tiempo') or contains(@text, 'timeout')"
            + " or contains(@text, 'error') or contains(@text, 'Error')]");

    /**
     * Toca el botón y espera el resultado hasta 3 minutos, con hasta 3 intentos.
     *
     * <p>
     * El error de tiempo de espera puede llegar como diálogo o como un aviso que aparece
     * abajo y desaparece en uno o dos segundos. Por eso se revisa cada 200 ms y, apenas
     * aparece, se guarda su texto y la captura antes de que se borre. Luego se cierra el
     * mensaje (si es diálogo) y se reintenta.
     * </p>
     */
    protected void clickWithRetry(By buttonLocator, By resultLocator, By timeoutLocator) {
        Exception lastError = null;
        String lastTimeoutMessage = "";
        int maxAttempts = 3;
        String caseId = System.getProperty("kata.current.case.id", "sin_caso");

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                clickSafely(buttonLocator);

                String[] errorText = { null };
                driver.manage().timeouts().implicitlyWait(Duration.ZERO);
                try {
                    // Se espera el resultado hasta 90 s (hay consultas que tardan ~40 s). Lo que se
                    // detecta al instante (cada 200 ms) son los errores: con un error no se espera,
                    // se captura, se cierra y se reintenta.
                    new WebDriverWait(driver, Duration.ofSeconds(90), Duration.ofMillis(200)).until(currentDriver -> {
                        if (!currentDriver.findElements(resultLocator).isEmpty()) {
                            return true;
                        }
                        List<WebElement> errors = currentDriver.findElements(timeoutLocator);
                        if (errors.isEmpty()) {
                            errors = currentDriver.findElements(ERROR_TOAST);
                        }
                        if (errors.isEmpty()) {
                            // Falla del servicio en cualquier botón (Consultar cliente, Vista 360,
                            // Procesar decisión): "RSE02: El servicio ... generó el error 'BadGateway'".
                            errors = currentDriver.findElements(SERVICE_ERROR_DIALOG);
                        }
                        if (errors.isEmpty() && !currentDriver.findElements(REQUIRED_FIELDS_DIALOG).isEmpty()) {
                            // La app pide completar campos antes de ejecutar la acción: reintentar
                            // no sirve. Se guarda la evidencia y se falla con el detalle.
                            StringBuilder detail = new StringBuilder();
                            for (WebElement text : currentDriver.findElements(By.xpath("//android.widget.TextView"))) {
                                String value = text.getText();
                                if (value != null && !value.isBlank() && !"ACEPTAR".equals(value)) {
                                    detail.append(detail.length() > 0 ? " | " : "").append(value.trim());
                                }
                            }
                            takeEvidence(caseId, "campos_requeridos");
                            throw new IllegalStateException("La app pide completar campos: " + detail);
                        }
                        if (errors.isEmpty()) {
                            return false;
                        }
                        // Primero el texto (es lo más rápido) y luego la captura: el aviso
                        // inferior se borra en segundos.
                        try {
                            errorText[0] = errors.get(0).getText();
                        } catch (StaleElementReferenceException gone) {
                            errorText[0] = "(el aviso desapareció antes de leerlo)";
                        }
                        takeEvidence(caseId, "tiempo_espera_intento");
                        return true;
                    });
                } finally {
                    driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(45));
                }

                if (errorText[0] == null) {
                    return; // apareció el resultado esperado
                }
                lastTimeoutMessage = errorText[0];
                ExecutionLog.error("Intento " + attempt + " de " + buttonLocator + ": " + lastTimeoutMessage);
                dismissMessageIfPresent();
            } catch (TimeoutException e) {
                lastError = e;
            } catch (IllegalStateException fatal) {
                throw fatal; // "Campos requeridos": no se reintenta
            } catch (Exception e) {
                lastError = e;
            }

            if (attempt < maxAttempts) {
                sleep(300); // reintento inmediato tras el error
            }
        }

        String detail = lastTimeoutMessage.isBlank() ? "" : " Último mensaje de la app: \"" + lastTimeoutMessage + "\".";
        throw new RuntimeException("La app no respondió tras " + maxAttempts + " intentos de " + buttonLocator
                + "." + detail, lastError);
    }

    /**
     * Busca sin esperar. Las búsquedas para saber si algo NO está deben ir sin espera
     * implícita: con la de 45 s cada consulta vacía tardaba 45 s (eso causaba las demoras
     * después de "Actualización exitosa" y antes de reintentar un tiempo de espera).
     */
    protected List<WebElement> findNow(By locator) {
        driver.manage().timeouts().implicitlyWait(Duration.ZERO);
        try {
            return driver.findElements(locator);
        } finally {
            driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(45));
        }
    }

    /** Cierra el diálogo de la app (botón ACEPTAR) si está abierto. */
    protected void dismissMessageIfPresent() {
        List<WebElement> accept = findNow(By.xpath("//android.widget.TextView[@text=\"ACEPTAR\"]"));
        if (!accept.isEmpty()) {
            accept.get(0).click();
            sleep(500);
        }
    }

    public void findTextInDropDown(By locator, String location) {
        sleep(1000);
        clickComposeDropdown(locator);
        selectDropdownOption(location);
    }

    /**
     * Abre un desplegable con buscador, escribe el texto y elige la opción.
     *
     * <p>
     * No se oculta el teclado: en Android eso puede enviar "atrás" y cerrar la ventana
     * del buscador antes de elegir (la opción queda arriba, visible sobre el teclado).
     * Si la opción no aparece, se intenta abrir el desplegable una vez más.
     * </p>
     */
    public void findTextWithSearch(By locator, By searchLocator, String text) {
        int maxAttempts = 2;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            clickComposeDropdown(locator);
            waitForVisibility(searchLocator);
            type(searchLocator, text);
            if (isPresentWithin(byVisibleText(text), Duration.ofSeconds(15))) {
                sleep(300);
                click(byVisibleText(text));
                return;
            }
            System.out.println("⚠️ No apareció '" + text + "' en el buscador (intento " + attempt + ").");
            sleep(500);
        }
        throw new IllegalStateException("No se encontró '" + text + "' en el buscador de " + locator
                + ". Revise que el valor del Excel exista en la lista de la app.");
    }
}