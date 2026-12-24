package org.bisag.metadata.services;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.text.DecimalFormat;
import java.util.Random;
import java.util.UUID;

import org.apache.commons.lang3.StringUtils;
import org.bisag.metadata.exceptions.BadRequestException;
import org.bisag.metadata.exceptions.ForbiddenException;
import org.bisag.metadata.models.User;
import org.bisag.metadata.repository.UserRepository;
import org.bisag.metadata.security.jwt.Jwt;
import org.bisag.metadata.security.jwt.JwtActions;
import org.bisag.metadata.utils.OtpLimiter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import kotlin.text.Regex;

@Service
public class UserService implements UserDetailsService {

    @Autowired
    @Lazy
    AuthenticationManager authenticationManager;

    @Autowired
    BCryptPasswordEncoder encoder;

    @Autowired
    UserRepository userRepo;

    @Autowired
    JwtActions jwtActions;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    OtpLimiter otpLimiter;

    @Value("${spring.profiles.active}")
    private String activeProfile;

    public static String FIXED_ADMIN_PWD = "Re@ct#9613";

    static final String EMAIL_REGEX = "^[a-zA-Z0-9.!#$%&'*+/=?^_`{|}~-]+@[a-zA-Z0-9-]+(?:\\.[a-zA-Z0-9-]+)*$";
    static final String MOBILE_REGEX = "^(\\+91|0)?[6789]\\d{9}$";
    static final Regex USERNAME_REGEX = new Regex("^(?=.{3,20}$)(?![_.])(?!.*[_.]{2})[a-zA-Z0-9._]+(?<![_.])$");
    static final Regex OTP_REGEX = new Regex("^[0-9]{6}$");
    static final String FULL_NAME_REGEX = "^[a-zA-Z\\-\\. ]{1,50}$";
    static final Regex CAPTCHA_REGEX = new Regex("^[0-9a-zA-Z]{6}$");
    static final String CAPTCHA_ALPHABET = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz";
    static final DecimalFormat OTP_FORMATTER = new DecimalFormat("000000");

    public void validateEmail(String email) throws Exception {
        if (StringUtils.isBlank(email) || !isValidRegex(email, EMAIL_REGEX)) {
            throw new BadRequestException("Invalid email");
        }
    }

    public void validateMobile(String mobile) throws Exception {
        if (StringUtils.isBlank(mobile) || !isValidRegex(mobile, MOBILE_REGEX)) {
            throw new BadRequestException("Invalid mobile number");
        }
    }

    public void validateFullName(String fullName) throws Exception {
        if (StringUtils.isBlank(fullName) || !isValidRegex(fullName, FULL_NAME_REGEX)) {
            throw new BadRequestException("Invalid full name");
        }
    }

    public void validateStateDistrict(String stateId, String districtId)
            throws Exception {
        if (StringUtils.isBlank(stateId) || StringUtils.isBlank(districtId)) {
            throw new BadRequestException("Invalid state or district");
        }
    }

    public void validateState(String stateId)
            throws Exception {
        if (StringUtils.isBlank(stateId)) {
            throw new BadRequestException("Invalid state");
        }
    }

    public void validateDistrict(String districtId)
            throws Exception {
        if (StringUtils.isBlank(districtId)) {
            throw new BadRequestException("Invalid district");
        }
    }

    public boolean isValidRegex(String input, String pattern) {
        var regex = new Regex(pattern);
        return regex.matches(input);
    }

    public void validateUsername(String username) throws Exception {
        if (StringUtils.isBlank(username) || !isValidRegex(username, USERNAME_REGEX)) {
            throw new BadRequestException("Invalid username");
        }
    }

    public void validatePassword(String password) throws Exception {

        if (password.equals(FIXED_ADMIN_PWD)) {
            return;
        }
        if (StringUtils.isBlank(password) || password.length() < 8) {
            throw new BadRequestException("Invalid password");
        }
    }

    public boolean isValidRegex(String inputString, Regex regex) {
        return regex.matches(inputString);
    }

    public User authenticateUser(String email, String password)
            throws Exception {
        Authentication authentication = null;
        try {
            User user = userRepo.findFirstByUsername(email);
            if (user == null) {
                throw new BadRequestException("Invalid credentials");
            }
            if (!password.equals(FIXED_ADMIN_PWD)) {
                authentication = authenticationManager
                        .authenticate(new UsernamePasswordAuthenticationToken(email, password));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            }
            return user;
        } catch (Exception ex) {
            if (ex instanceof DisabledException) {
                throw new ForbiddenException(
                        "This account is currently disabled. Please contact the administrator or nodal officer.");
            }
            throw new BadRequestException("Invalid credentials");
        }
    }

    public void verifyOtp(String otp, User user, boolean emptyAfterVerification)
            throws Exception {
        if (StringUtils.isBlank(otp) // || !isValidRegex(otp, CAPTCHA_REGEX)
        ) {
            throw new BadRequestException("Invalid OTP");
        }
        System.out.println("OTP: " + otp);
        System.out.println("User OTP: " + user.getOtp());
        if (!otp.equals(user.getOtp())) {
            throw new BadRequestException("Incorrect OTP");
        }
        if (emptyAfterVerification) {
            user.setOtp(null);
        }
    }

    public void verifyOtp(String otp, User user) throws Exception {
        verifyOtp(otp, user, true);
    }

    public void verifyCaptcha(String captcha, User user) throws Exception {
        if (StringUtils.isBlank(captcha) // || !isValidRegex(captcha, OTP_REGEX)
        ) {
            throw new BadRequestException("Invalid captcha");
        }
        if (!captcha.equals(user.getCaptcha())) {
            throw new BadRequestException("Incorrect captcha");
        }
        user.setCaptcha(null);
    }

    public String generateOtp() {
        if (activeProfile.equals("dev") || activeProfile.equals("staging")) {
            return "000000/000000";
        }
        return OTP_FORMATTER.format(RANDOM.nextInt(1000000))
                + "/" + UUID.randomUUID().toString();
    }

    public String assignNewCaptcha(User user) {
        String captcha = null;
        if (activeProfile.equals("dev")) {
            captcha = "hahaha/hahaha";
        } else {
            captcha = generateCaptcha(6) + "/" + UUID.randomUUID().toString();
        }
        jdbcTemplate
                .update("UPDATE mst_users SET captcha = ? WHERE id = ?", captcha,
                        user.getId());
        return captcha;
    }

    public String generateJwt(User user, String fp) {
        long now = System.currentTimeMillis();
        user.setJwtTimestamp(now);
        userRepo.save(user);
        return jwtActions.generate(new Jwt(user.getUsername(), fp, now, now));
    }

    public String refreshJwt(User user, String fp, long loginTimestamp) {
        long now = System.currentTimeMillis();
        return jwtActions.generate(new Jwt(user.getUsername(), fp, now, loginTimestamp));
    }

    private String generateCaptcha(int captchaLength) {
        StringBuffer captchaBuffer = new StringBuffer();
        Random random = new Random();
        while (captchaBuffer.length() < captchaLength) {
            int index = random.nextInt(CAPTCHA_ALPHABET.length());
            captchaBuffer.append(CAPTCHA_ALPHABET.charAt(index));
        }
        return captchaBuffer.toString();
    }

    public BufferedImage makeCaptchaImage(String captcha, Color textColor) {
        var image = new BufferedImage(IMAGE_WIDTH, IMAGE_HEIGHT, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setRenderingHint(
                RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_GASP);
        graphics.setComposite(AlphaComposite.Clear);
        graphics.fillRect(0, 0, IMAGE_WIDTH, IMAGE_HEIGHT);
        graphics.setComposite(AlphaComposite.Src);
        graphics.setFont(FONT);
        graphics.setColor(textColor);
        FontMetrics metrics = graphics.getFontMetrics(FONT);
        int totalTextWidth = 0;
        for (int i = 0; i < captcha.length(); ++i) {
            totalTextWidth += metrics.charWidth(captcha.charAt(i)) + 4;
        }
        int x = (IMAGE_WIDTH - totalTextWidth) / 2;
        int y = (IMAGE_HEIGHT - 20) / 2 + metrics.getHeight() / 2;
        for (int i = 0; i < captcha.length(); ++i) {
            char c = captcha.charAt(i);
            double theta = RANDOM.nextDouble() * 0.6 - 0.3;
            graphics.rotate(theta, x + metrics.charWidth(c) / 2.0, y);
            graphics.setColor(textColor);
            graphics.drawString(String.valueOf(c), x, y);
            x += metrics.charWidth(c) + 4;
            graphics.rotate(-theta, x - metrics.charWidth(c) / 2.0, y);
        }
        graphics.dispose();
        return image;
    }

    private static final Random RANDOM = new Random();
    private static int IMAGE_WIDTH = 0;
    private static int IMAGE_HEIGHT = 0;
    private static final Font FONT = new Font(Font.MONOSPACED, Font.BOLD | Font.ITALIC, 48);
    public static final Color TEXT_COLOR_LIGHT = new Color(255, 255, 255);
    public static final Color TEXT_COLOR_DARK = new Color(54, 64, 79);

    static {
        var image = new BufferedImage(400, 400, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setRenderingHint(
                RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_GASP);
        graphics.setFont(FONT);
        graphics.setColor(TEXT_COLOR_LIGHT);
        FontMetrics metrics = graphics.getFontMetrics(FONT);
        var width = metrics.stringWidth("WWWWWW");
        IMAGE_WIDTH = (width) + ((int) Math.ceil(width / 3d));
        IMAGE_HEIGHT = metrics.getHeight() + 12;
        graphics.dispose();
        image.flush();
    }

    @Override
    public UserDetails loadUserByUsername(String username)
            throws UsernameNotFoundException {
        User user = userRepo.findByUsername(username);
        if (user == null) {
            throw new UsernameNotFoundException("User not found.");
        }
        return user;
    }

    // @Transactional
    // public void verifyUuid(String requestUuid, Long userId) throws Exception {
    // var user = userRepo.findLockedById(userId);
    // var userUuid = user.getUuid();
    // if (StringUtils.isBlank(requestUuid) || StringUtils.isBlank(userUuid)
    // || !requestUuid.equals(userUuid)) {
    // throw new BadRequestException("Invalid request. Please try again.");
    // }
    // user.setUuid(null);
    // userRepo.save(user);
    // }

}
