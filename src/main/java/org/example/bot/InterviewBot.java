    package org.example.bot;

    import lombok.RequiredArgsConstructor;
    import org.example.model.*;
    import org.example.repository.*;
    import org.springframework.beans.factory.annotation.Value;
    import org.springframework.stereotype.Component;
    import org.telegram.telegrambots.bots.TelegramLongPollingBot;
    import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
    import org.telegram.telegrambots.meta.api.objects.Update;

    import java.time.LocalDateTime;
    import java.time.format.DateTimeFormatter;
    import java.util.*;

    @Component
    @RequiredArgsConstructor
    public class InterviewBot extends TelegramLongPollingBot {

        private final UserRepository userRepository;
        private final TimeSlotRepository timeSlotRepository;
        private final InterviewRepository interviewRepository;

        @Value("${telegram.bot.username}")
        private String username;

        @Value("${telegram.bot.token}")
        private String token;

        private final Map<Long, String> userState = new HashMap<>();

        @Override
        public String getBotUsername() {
            return username;
        }

        @Override
        public String getBotToken() {
            return token;
        }

        @Override
        public void onUpdateReceived(Update update) {

            if (!update.hasMessage() || !update.getMessage().hasText()) return;

            Long chatId = update.getMessage().getChatId();
            String text = update.getMessage().getText();

            User user = userRepository.findByTelegramId(chatId).orElse(null);

            if (text.equals("/start")) {
                handleStart(chatId);
                return;
            }

            if (user == null) {
                send(chatId, "Сначала нажмите /start");
                return;
            }

            switch (user.getRole()) {
                case OWNER -> handleOwner(chatId, text);
                case EMPLOYEE -> handleEmployee(chatId, text);
                case CLIENT -> handleClient(chatId, text);
            }
        }

        // ========================= START =========================

        private void handleStart(Long chatId) {

            Optional<User> existing = userRepository.findByTelegramId(chatId);

            if (existing.isPresent()) {
                showMenu(existing.get());
                return;
            }

            User user = new User();
            user.setTelegramId(chatId);
            user.setRole(Role.CLIENT);
            userRepository.save(user);

            send(chatId, "Вы зарегистрированы как клиент.");
            showMenu(user);
        }

        // ========================= OWNER =========================

        private void handleOwner(Long chatId, String text) {

            if (text.equals("Добавить сотрудника")) {
                userState.put(chatId, "ADD_EMPLOYEE");
                send(chatId, "Введите имя сотрудника:");
                return;
            }

            if ("ADD_EMPLOYEE".equals(userState.get(chatId))) {
                User employee = new User();
                employee.setName(text);
                employee.setRole(Role.EMPLOYEE);
                employee.setEmployeeCode(UUID.randomUUID().toString().substring(0,6));
                userRepository.save(employee);

                send(chatId, "Сотрудник добавлен. Код: " + employee.getEmployeeCode());
                userState.remove(chatId);
            }

            if (text.equals("Добавить слот")) {
                userState.put(chatId, "ADD_SLOT");
                send(chatId, "Введите дату в формате yyyy-MM-dd HH:mm");
            }

            if ("ADD_SLOT".equals(userState.get(chatId))) {
                LocalDateTime dt = LocalDateTime.parse(text,
                        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));

                TimeSlot slot = new TimeSlot();
                slot.setDateTime(dt);
                slot.setVenue(Venue.ANIMA);
                timeSlotRepository.save(slot);

                send(chatId, "Слот добавлен.");
                userState.remove(chatId);
            }
        }

        // ========================= EMPLOYEE =========================

        private void handleEmployee(Long chatId, String text) {

            if (text.equals("Добавить клиента")) {
                userState.put(chatId, "EMP_ADD_CLIENT");
                send(chatId, "Введите имя клиента:");
                return;
            }

            if ("EMP_ADD_CLIENT".equals(userState.get(chatId))) {

                User employee = userRepository.findByTelegramId(chatId).get();

                User client = new User();
                client.setName(text);
                client.setRole(Role.CLIENT);
                client.setReferredBy(employee);

                userRepository.save(client);

                send(chatId, "Клиент добавлен.");
                userState.remove(chatId);
            }
        }

        // ========================= CLIENT =========================

        private void handleClient(Long chatId, String text) {

            if (text.equals("Записаться")) {

                List<TimeSlot> slots = timeSlotRepository.findAll();

                if (slots.isEmpty()) {
                    send(chatId, "Нет доступных дат.");
                    return;
                }

                StringBuilder sb = new StringBuilder("Доступные слоты:\n");

                for (TimeSlot slot : slots) {
                    sb.append(slot.getId())
                            .append(" - ")
                            .append(slot.getDateTime())
                            .append(" ")
                            .append(slot.getVenue())
                            .append("\n");
                }

                send(chatId, sb.toString());
                userState.put(chatId, "CHOOSE_SLOT");
                return;
            }

            if ("CHOOSE_SLOT".equals(userState.get(chatId))) {

                Long slotId = Long.parseLong(text);
                TimeSlot slot = timeSlotRepository.findById(slotId).orElse(null);

                if (slot == null) {
                    send(chatId, "Неверный ID.");
                    return;
                }

                User client = userRepository.findByTelegramId(chatId).get();

                Interview interview = new Interview();
                interview.setClient(client);
                interview.setTimeSlot(slot);

                interviewRepository.save(interview);

                send(chatId, "Вы записаны ✅");
                userState.remove(chatId);
            }

            if (text.equals("Запросить звонок")) {
                User client = userRepository.findByTelegramId(chatId).get();

                List<Interview> interviews = interviewRepository.findByClient_Id(client.getId());

                if (!interviews.isEmpty()) {
                    Interview interview = interviews.get(0);
                    interview.setRequestCall(true);
                    interviewRepository.save(interview);
                    send(chatId, "Запрос на звонок отправлен.");
                }
            }
        }

        // ========================= MENU =========================

        private void showMenu(User user) {

            if (user.getRole() == Role.OWNER) {
                send(user.getTelegramId(),
                        "Меню:\nДобавить сотрудника\nДобавить слот");
            }

            if (user.getRole() == Role.EMPLOYEE) {
                send(user.getTelegramId(),
                        "Меню:\nДобавить клиента");
            }

            if (user.getRole() == Role.CLIENT) {
                send(user.getTelegramId(),
                        "Меню:\nЗаписаться\nЗапросить звонок");
            }
        }

        public void send(Long chatId, String text) {
            try {
                execute(SendMessage.builder()
                        .chatId(chatId.toString())
                        .text(text)
                        .build());
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }