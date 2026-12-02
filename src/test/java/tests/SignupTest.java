package tests;

import jakarta.mail.Folder;
import jakarta.mail.Message;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.Session;
import jakarta.mail.Store;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.interactions.Actions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SignupTest {

    private static final String GMAIL = "testnishanttest@gmail.com";
    private static final String OTP_SENDER = "theauthorizedpartner.com";
    private static final String PASSWORD = "Test@777";   // signup form ko password

    private static final String PDF_TEXT = "Thanks for opportunity to test";

    private static final String[] COUNTRIES = {"Canada", "Australia", "UK", "USA", "Japan", "Germany", "New Zealand"};
    private static final String[] CERTIFICATES = {
            "ICEF Certified Education Agent", "British Council Certified Agent",
            "PIER Certified Agent", "QEAC Certified Counsellor"};

    // Random select ma skip garne junk option
    private static final List<String> JUNK_OPTIONS = List.of("Eleven", "Test");

    // Dui type ko dropdown option: Radix Select (role=option) ya custom div (cursor-pointer)
    private static final By DROPDOWN_OPTION = By.xpath(
            "//*[@role='option'] | "
                    + "//div[contains(@class,'cursor-pointer') and contains(@class,'hover:bg-accent')][span]");

    private WebDriver driver;
    private WebDriverWait wait;

    @Test
    public void signupTest() throws Exception {

        String appPassword = System.getenv("GMAIL_APP_PASSWORD");
        if (appPassword == null || appPassword.isBlank()) {
            throw new IllegalStateException("GMAIL_APP_PASSWORD environment variable set gareko chhaina");
        }

        // Har run ma naya email ra naya phone
        String signupEmail = "testnishanttest+run" + System.currentTimeMillis() + "@gmail.com";
        String phone = randomPhone();
        System.out.println("Phone: " + phone);

        driver = new ChromeDriver();
        wait = new WebDriverWait(driver, Duration.ofSeconds(15));

        try {
            driver.get("https://authorized-partner.vercel.app/login");
            driver.manage().window().maximize();

            // Login page -> Sign Up
            wait.until(ExpectedConditions.elementToBeClickable(By.linkText("Sign Up"))).click();

            // Terms checkbox
            By terms = By.id("remember");
            wait.until(ExpectedConditions.elementToBeClickable(terms)).click();
            wait.until(ExpectedConditions.attributeToBe(terms, "aria-checked", "true"));
            clickButton("Continue");

            // ===== Step 1: Set up your Account =====
            fill("Enter Your First Name", "Nishant");
            fill("Enter Your Last Name", "Raj Khadka");
            fill("Enter Your Email Address", signupEmail);
            fill("00-00000000", phone);

            List<WebElement> pw = driver.findElements(By.cssSelector("input[type='password']"));
            pw.get(0).sendKeys(PASSWORD);
            pw.get(1).sendKeys(PASSWORD);

            long since = System.currentTimeMillis();   // Next click bhanda aghi time record
            clickButton("Next");

            // ===== Email Verification: OTP Gmail bata =====
            String otp = readOtp(GMAIL, appPassword, since);
            System.out.println("OTP received");

            wait.until(d -> !d.findElements(By.cssSelector(
                    "input[maxlength='1'], input[maxlength='6'], input[autocomplete='one-time-code']")).isEmpty());

            List<WebElement> boxes = driver.findElements(By.cssSelector("input[maxlength='1']"));
            if (boxes.size() == 6) {
                for (int i = 0; i < 6; i++) {
                    boxes.get(i).sendKeys(String.valueOf(otp.charAt(i)));
                }
            } else {
                driver.findElement(By.cssSelector(
                        "input[maxlength='6'], input[autocomplete='one-time-code']")).sendKeys(otp);
            }
            clickButton("Verify Code");

            // ===== Step 2: Agency Details =====
            fill("Enter Agency Name", "NishantTech");
            fill("Enter Your Role in Agency", "CEO");
            fill("Enter Your Agency Email Address", "nishantrajkhadka@gmail.com");
            fill("Enter Your Agency Website", "nishanttech.com");   // https:// pahile nai cha
            fill("Enter Your Agency Address", "Pepsicola, Kathmandu");
            selectOption("Select Your Region of Operation", "Nepal");
            clickButton("Next");

            // ===== Step 3: Professional Experience =====
            wait.until(ExpectedConditions.visibilityOfElementLocated(
                    By.xpath("//*[normalize-space()='Select Your Experience Level']")));
            selectOption("Select Your Experience Level", null);                    // random years
            fill("Enter an approximate number.", String.valueOf(rand(1, 99)));     // 100 bhanda kam
            fill("E.g., Undergraduate admissions to Canada.", "Undergraduate admissions to " + pick(COUNTRIES));
            fill("E.g., 90", String.valueOf(rand(1, 100)));                        // success metrics %
            tickRandomCheckboxes();                                                // services provided
            clickButton("Next");

            // ===== Step 4: Verification and Preferences =====
            wait.until(ExpectedConditions.visibilityOfElementLocated(
                    By.cssSelector("input[placeholder*='Enter your registration number']")));
            fill("Enter your registration number", String.valueOf(rand(10_000_000, 99_999_999)));
            selectOption("Select Your Preferred Countries", null);                 // random country
            new Actions(driver).sendKeys(Keys.ESCAPE).perform();                   // multi-select bhaye band garne
            tickRandomCheckboxes();                                                // institution types
            fill("E.g., ICEF Certified Education Agent", pick(CERTIFICATES));

            // Random PDF banayera dubai upload box ma halne
            Path pdf1 = createPdf("company_registration_" + rand(1000, 9999), PDF_TEXT);
            Path pdf2 = createPdf("educational_certificate_" + rand(1000, 9999), PDF_TEXT);
            System.out.println("PDF 1: " + pdf1);
            System.out.println("PDF 2: " + pdf2);
            uploadFiles(pdf1, pdf2);

            clickButton("Submit");

            Thread.sleep(3000);   // submit pachi page change hune time
            System.out.println("Current URL: " + driver.getCurrentUrl());

        } finally {
            // Debug garda comment rakhnus, final submission ma uncomment garnus
            // driver.quit();
        }
    }

    // ================= Selenium helpers =================

    private void fill(String placeholder, String text) {
        WebElement el = wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.cssSelector("input[placeholder*='" + placeholder + "']")));
        jsClick(el);
        el.clear();
        el.sendKeys(text);
        if (!text.equals(el.getAttribute("value"))) {
            // React input ma sendKeys nabasyo bhane JS bata value set garne
            ((JavascriptExecutor) driver).executeScript(
                    "var el=arguments[0];"
                            + "var set=Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype,'value').set;"
                            + "set.call(el,arguments[1]);"
                            + "el.dispatchEvent(new Event('input',{bubbles:true}));", el, text);
        }
    }

    private void clickButton(String label) {
        WebElement btn = wait.until(ExpectedConditions.elementToBeClickable(
                By.xpath("//button[normalize-space()='" + label + "']")));
        jsClick(btn);
    }

    private void jsClick(WebElement el) {
        ((JavascriptExecutor) driver).executeScript("arguments[0].scrollIntoView({block:'center'});", el);
        el.click();
    }

    /** Custom dropdown kholera option select garne. optionText == null bhaye random option. */
    private void selectOption(String triggerText, String optionText) {
        By trigger = By.xpath("//*[normalize-space()='" + triggerText + "']"
                + "/ancestor-or-self::*[self::button or @role='combobox'][1]");
        jsClick(wait.until(ExpectedConditions.elementToBeClickable(trigger)));

        wait.until(d -> !d.findElements(DROPDOWN_OPTION).isEmpty());

        if (optionText != null) {
            WebElement opt = wait.until(ExpectedConditions.elementToBeClickable(By.xpath(
                    "//*[@role='option'][normalize-space()='" + optionText + "'] | "
                            + "//div[contains(@class,'cursor-pointer')][span[normalize-space()='" + optionText + "']]")));
            jsClick(opt);
        } else {
            List<WebElement> options = new ArrayList<>();
            for (WebElement o : driver.findElements(DROPDOWN_OPTION)) {
                if (o.isDisplayed() && !JUNK_OPTIONS.contains(o.getText().trim())) {
                    options.add(o);
                }
            }
            jsClick(options.get(rand(0, options.size() - 1)));
        }
    }

    /** Visible checkbox madhye kam se kam 1, random kati ota tick garne. */
    private void tickRandomCheckboxes() {
        List<WebElement> boxes = new ArrayList<>();
        for (WebElement b : driver.findElements(By.cssSelector("button[role='checkbox']"))) {
            if (b.isDisplayed()) boxes.add(b);
        }
        Collections.shuffle(boxes);
        int count = rand(1, boxes.size());
        for (int i = 0; i < count; i++) {
            WebElement box = boxes.get(i);
            jsClick(box);
            wait.until(ExpectedConditions.attributeToBe(box, "aria-checked", "true"));
        }
        System.out.println("Ticked " + count + " checkbox");
    }

    /** Ek ek garera file upload garne (input[type=file] hidden bhaye pani kaam garcha). */
    private void uploadFiles(Path... files) throws InterruptedException {
        for (int i = 0; i < files.length; i++) {
            List<WebElement> inputs = driver.findElements(By.cssSelector("input[type='file']"));
            if (inputs.isEmpty()) {
                throw new IllegalStateException("input[type='file'] bhetiyena");
            }
            // Dubai box ko alag input bhaye i-th, ek matra bhaye same input
            WebElement input = inputs.get(Math.min(i, inputs.size() - 1));
            ((JavascriptExecutor) driver).executeScript(
                    "arguments[0].style.display='block';"
                            + "arguments[0].style.visibility='visible';"
                            + "arguments[0].style.opacity=1;", input);
            input.sendKeys(files[i].toAbsolutePath().toString());
            Thread.sleep(1500);   // upload process hune time
        }
    }

    // ================= Utility helpers =================

    private static int rand(int min, int max) {
        return ThreadLocalRandom.current().nextInt(min, max + 1);
    }

    private static String pick(String[] arr) {
        return arr[rand(0, arr.length - 1)];
    }

    // 10 digit Nepali mobile: 98/97 + 8 digit
    private static String randomPhone() {
        String prefix = ThreadLocalRandom.current().nextBoolean() ? "98" : "97";
        return prefix + String.format("%08d", ThreadLocalRandom.current().nextInt(100_000_000));
    }

    /** Library bina simple 1-page PDF banaune (ASCII text matra). */
    private static Path createPdf(String name, String text) throws IOException {
        String stream = "BT /F1 24 Tf 72 700 Td (" + text + ") Tj ET";
        String[] objs = {
                "<< /Type /Catalog /Pages 2 0 R >>",
                "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Contents 4 0 R "
                        + "/Resources << /Font << /F1 5 0 R >> >> >>",
                "<< /Length " + stream.length() + " >>\nstream\n" + stream + "\nendstream",
                "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>"
        };

        StringBuilder sb = new StringBuilder("%PDF-1.4\n");
        int[] offsets = new int[objs.length];
        for (int i = 0; i < objs.length; i++) {
            offsets[i] = sb.length();
            sb.append(i + 1).append(" 0 obj\n").append(objs[i]).append("\nendobj\n");
        }
        int xref = sb.length();
        sb.append("xref\n0 ").append(objs.length + 1).append("\n0000000000 65535 f \n");
        for (int off : offsets) {
            sb.append(String.format("%010d 00000 n \n", off));
        }
        sb.append("trailer\n<< /Size ").append(objs.length + 1).append(" /Root 1 0 R >>\n")
                .append("startxref\n").append(xref).append("\n%%EOF");

        Path file = Files.createTempFile(name + "_", ".pdf");
        Files.write(file, sb.toString().getBytes(StandardCharsets.US_ASCII));
        return file;
    }

    // ================= Gmail OTP helpers =================

    private static String readOtp(String user, String appPassword, long since) throws Exception {
        Properties props = new Properties();
        props.put("mail.store.protocol", "imaps");

        Store store = Session.getInstance(props).getStore();
        store.connect("imap.gmail.com", user, appPassword);
        Folder inbox = store.getFolder("INBOX");
        inbox.open(Folder.READ_ONLY);

        try {
            long end = System.currentTimeMillis() + 60_000;   // 60 sec samma parkhane
            Pattern otpPattern = Pattern.compile("(?<![#\\w])(\\d{6})(?![\\w])");

            while (System.currentTimeMillis() < end) {
                int count = inbox.getMessageCount();
                for (int i = count; i > Math.max(0, count - 5); i--) {
                    Message m = inbox.getMessage(i);

                    if (m.getReceivedDate() == null
                            || m.getReceivedDate().getTime() < since - 5000) continue;

                    String from = m.getFrom()[0].toString().toLowerCase();
                    if (!from.contains(OTP_SENDER)) continue;

                    System.out.println("Mail: " + from + " | " + m.getSubject());

                    String body = bodyText(m).replaceAll("<[^>]*>", " ");
                    Matcher mt = otpPattern.matcher(body);
                    if (mt.find()) return mt.group(1);
                }
                Thread.sleep(3000);
            }
            throw new RuntimeException("OTP email aayena (60s timeout)");
        } finally {
            inbox.close(false);
            store.close();
        }
    }

    private static String bodyText(Part p) throws Exception {
        if (p.isMimeType("text/*")) return p.getContent().toString();
        if (p.isMimeType("multipart/*")) {
            Multipart mp = (Multipart) p.getContent();
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < mp.getCount(); i++) sb.append(bodyText(mp.getBodyPart(i)));
            return sb.toString();
        }
        return "";
    }
}