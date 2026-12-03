import os
import sqlite3
import threading
from datetime import datetime, timedelta
from typing import Any, Dict, List, Optional

CREATOR_ADMIN_EMAIL = "aminadavletbek32@gmail.com"
DB_PATH = os.path.join(os.path.dirname(os.path.abspath(__file__)), "patchnote_kaznu.db")
_LOCK = threading.Lock()


def _normalize_email(email: str) -> str:
    return (email or "").strip().lower()


def _connect() -> sqlite3.Connection:
    conn = sqlite3.connect(DB_PATH, check_same_thread=False, timeout=10.0)
    conn.row_factory = sqlite3.Row
    conn.execute("PRAGMA journal_mode=WAL;")
    return conn


def init_db() -> None:
    with _LOCK:
        conn = _connect()
        try:
            conn.executescript(
                """
                CREATE TABLE IF NOT EXISTS users (
                    email TEXT PRIMARY KEY,
                    full_name TEXT NOT NULL,
                    role TEXT NOT NULL DEFAULT 'USER',
                    created_at TEXT NOT NULL
                );

                CREATE TABLE IF NOT EXISTS staff (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    full_name TEXT NOT NULL,
                    department TEXT NOT NULL,
                    specialization TEXT NOT NULL,
                    phone TEXT DEFAULT '',
                    active INTEGER DEFAULT 1
                );

                CREATE TABLE IF NOT EXISTS tickets (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    kind TEXT NOT NULL,
                    title TEXT NOT NULL,
                    category TEXT NOT NULL,
                    location TEXT NOT NULL,
                    description TEXT NOT NULL,
                    proposed_solution TEXT DEFAULT '',
                    expected_effect TEXT DEFAULT '',
                    status TEXT NOT NULL,
                    priority TEXT NOT NULL,
                    assignee_name TEXT DEFAULT '',
                    assignee_department TEXT DEFAULT '',
                    deadline_hours INTEGER DEFAULT 48,
                    due_at TEXT NOT NULL,
                    reaction_minutes INTEGER DEFAULT 0,
                    resolution_minutes INTEGER DEFAULT 0,
                    overdue INTEGER DEFAULT 0,
                    reopened_count INTEGER DEFAULT 0,
                    delay_reason TEXT DEFAULT '',
                    completion_comment TEXT DEFAULT '',
                    rejection_reason TEXT DEFAULT '',
                    feasibility_note TEXT DEFAULT '',
                    risk_level TEXT DEFAULT 'Низкий',
                    resource_estimate TEXT DEFAULT '',
                    before_photo TEXT DEFAULT '',
                    after_photo TEXT DEFAULT '',
                    rating INTEGER DEFAULT 0,
                    rating_feedback TEXT DEFAULT '',
                    author_name TEXT NOT NULL,
                    author_email TEXT DEFAULT '',
                    created_at TEXT NOT NULL,
                    updated_at TEXT NOT NULL
                );

                CREATE TABLE IF NOT EXISTS history (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    ticket_id INTEGER NOT NULL,
                    ticket_title TEXT NOT NULL,
                    actor_role TEXT NOT NULL,
                    actor_name TEXT NOT NULL,
                    action TEXT NOT NULL,
                    details TEXT DEFAULT '',
                    created_at TEXT NOT NULL
                );

                CREATE TABLE IF NOT EXISTS notifications (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    ticket_id INTEGER NOT NULL,
                    target_role TEXT NOT NULL,
                    recipient_email TEXT DEFAULT '',
                    title TEXT NOT NULL,
                    message TEXT NOT NULL,
                    unread INTEGER DEFAULT 1,
                    created_at TEXT NOT NULL
                );
                """
            )
            # Safe schema migration for existing local DB files
            ticket_cols = [r["name"] for r in conn.execute("PRAGMA table_info(tickets)").fetchall()]
            if "author_email" not in ticket_cols:
                conn.execute("ALTER TABLE tickets ADD COLUMN author_email TEXT DEFAULT ''")
            notif_cols = [r["name"] for r in conn.execute("PRAGMA table_info(notifications)").fetchall()]
            if "recipient_email" not in notif_cols:
                conn.execute("ALTER TABLE notifications ADD COLUMN recipient_email TEXT DEFAULT ''")

            # Ensure creator admin exists
            now = datetime.now().isoformat()
            conn.execute(
                "INSERT OR IGNORE INTO users (email, full_name, role, created_at) VALUES (?, ?, 'ADMIN', ?)",
                (CREATOR_ADMIN_EMAIL, "Администратор КазНУ (Создатель)", now),
            )
            conn.execute(
                "UPDATE users SET role = 'ADMIN' WHERE email = ?",
                (CREATOR_ADMIN_EMAIL,),
            )

            count = conn.execute("SELECT COUNT(*) FROM tickets").fetchone()[0]
            if count == 0:
                _seed_demo_data(conn)
            conn.commit()
        finally:
            conn.close()


def _seed_demo_data(conn: sqlite3.Connection) -> None:
    now = datetime.now()
    staff_rows = [
        ("Даурен Сейтов", "ИТ-департамент КазНУ", "Wi-Fi, сети и проекторы", "+7 701 412 19 34", 1),
        ("Марат Ахметов", "АХЧ / Электрика", "Освещение и электросети", "+7 707 884 31 10", 1),
        ("Ернар Токтаров", "Инженерно-тепловая служба", "Отопление и сантехника", "+7 702 553 70 18", 1),
        ("Асель Нурланова", "Служба кампуса", "Общежития и коворкинги", "+7 705 219 45 88", 1),
        ("Тимур Бекзатов", "Центр цифровизации", "Kaizen и QR-сервисы", "+7 777 602 11 94", 1),
    ]
    conn.executemany(
        "INSERT INTO staff (full_name, department, specialization, phone, active) VALUES (?, ?, ?, ?, ?)",
        staff_rows,
    )

    demo_tickets = [
        ("PROBLEM", "Не работает проектор и HDMI-порт в ауд. 314", "Аудитории и техника", "ГУК, ауд. 314",
         "Проектор Epson не выводит изображение перед лекцией.", "Проверить HDMI-кабель и лампу.", "",
         "NEW", "Высокий", "", "", 24, (now + timedelta(hours=18)).isoformat(), 0, 0, 0, 0,
         "", "", "", "", "Низкий", "", "", "", 0, "", "Айгерим Н. (ФИТ, 3 курс)", CREATOR_ADMIN_EMAIL,
         now.isoformat(), now.isoformat()),

        ("PROBLEM", "Обрывы Wi-Fi KazNU-Student в читальном зале", "Wi-Fi и Сеть", "Научная библиотека им. аль-Фараби, 2 этаж",
         "Скорость падает ниже 1 Мбит/с при нагрузке.", "Добавить точку доступа Wi-Fi 6.", "",
         "IN_PROGRESS", "Критический", "Даурен Сейтов", "ИТ-департамент КазНУ", 12,
         (now - timedelta(hours=6)).isoformat(), 18, 0, 1, 0,
         "Ожидание поставки PoE-коммутатора со склада", "", "", "", "Средний", "", "", "", 0, "", "Алихан М. (ФМО, 2 курс)", CREATOR_ADMIN_EMAIL,
         (now - timedelta(hours=18)).isoformat(), now.isoformat()),

        ("PROBLEM", "Замена перегоревших LED-ламп и розетки в секции Б", "Общежитие", "Общежитие №5, 4 этаж, к. 412",
         "Две потолочные LED-панели не горят, розетка искрит.", "Заменить светильники и блок розеток.", "",
         "ON_REVIEW", "Средний", "Марат Ахметов", "АХЧ / Электрика", 24,
         (now + timedelta(hours=8)).isoformat(), 25, 190, 0, 0,
         "", "Установлены 2 LED-панели 4000K и двойная розетка Legrand.", "", "", "Низкий", "", "", "", 0, "", "Диана С. (Мехмат)", CREATOR_ADMIN_EMAIL,
         (now - timedelta(hours=5)).isoformat(), now.isoformat()),

        ("PROBLEM", "Протечка крана радиатора в главном холле ГУК", "Отопление и сантехника", "ГУК, Главный холл, 1 этаж",
         "Капает горячая вода из вентиля батареи.", "Перекрыть стояк и заменить клапан.", "",
         "COMPLETED", "Высокий", "Ернар Токтаров", "Инженерно-тепловая служба", 8,
         (now + timedelta(hours=4)).isoformat(), 12, 210, 0, 0,
         "", "Клапан заменён, протечка устранена.", "", "", "Низкий", "", "", "", 5, "Отреагировали за 12 минут, всё чисто!", "Камила Б. (Физтех)", CREATOR_ADMIN_EMAIL,
         (now - timedelta(hours=8)).isoformat(), now.isoformat()),

        ("KAIZEN", "QR-таблички со статусом свободных аудиторий ГУК", "Цифровизация", "ГУК, этажи 1–5",
         "Студентам сложно быстро найти свободную аудиторию между парами.",
         "Разместить QR-таблички у дверей с живым расписанием из Univer.",
         "Экономия до 15 мин поиска и +22% загрузки аудиторий.",
         "NEW", "Средний", "", "", 120, (now + timedelta(hours=96)).isoformat(), 0, 0, 0, 0,
         "", "", "", "", "Низкий", "Минимальный бюджет", "", "", 0, "", "Жансая К. (ФИТ, магистрант)", CREATOR_ADMIN_EMAIL,
         now.isoformat(), now.isoformat()),

        ("KAIZEN", "Станции быстрой зарядки Type-C и эко-урны в библиотеке", "Библиотека", "Научная библиотека им. аль-Фараби",
         "Не хватает розеток для ноутбуков, нет раздельного сбора.",
         "Установить 4 стойки с USB-C PD и 3-секционные эко-урны.",
         "Комфорт студентов и сбор 80 кг макулатуры в месяц.",
         "COMPLETED", "Высокий", "Тимур Бекзатов", "Центр цифровизации", 96,
         (now + timedelta(hours=24)).isoformat(), 40, 1440, 0, 0,
         "", "Установлены 4 зарядные тумбы USB-C PD 65W и эко-урны.", "", "Одобрено: низкие риски, высокий эффект.", "Низкий", "Фонд студ. инициатив", "", "", 5, "Пользуемся каждый день!", "Эко-клуб КазНУ", CREATOR_ADMIN_EMAIL,
         (now - timedelta(days=2)).isoformat(), now.isoformat()),
    ]

    conn.executemany(
        """
        INSERT INTO tickets (
            kind, title, category, location, description, proposed_solution, expected_effect,
            status, priority, assignee_name, assignee_department, deadline_hours, due_at,
            reaction_minutes, resolution_minutes, overdue, reopened_count, delay_reason,
            completion_comment, rejection_reason, feasibility_note, risk_level, resource_estimate,
            before_photo, after_photo, rating, rating_feedback, author_name, author_email, created_at, updated_at
        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """,
        demo_tickets,
    )

    conn.execute(
        "INSERT INTO notifications (ticket_id, target_role, recipient_email, title, message, unread, created_at) VALUES (?, ?, ?, ?, ?, 1, ?)",
        (3, "USER", CREATOR_ADMIN_EMAIL, "Ожидает подтверждения", "Марат Ахметов прикрепил отчёт «После» (общ. №5). Оцените 1–5 ★.", now.isoformat()),
    )
    conn.execute(
        "INSERT INTO notifications (ticket_id, target_role, recipient_email, title, message, unread, created_at) VALUES (?, ?, ?, ?, ?, 1, ?)",
        (2, "STAFF", "", "Просрочен дедлайн", "Заявка «Wi-Fi в библиотеке» требует обновления.", now.isoformat()),
    )
    conn.execute(
        "INSERT INTO history (ticket_id, ticket_title, actor_role, actor_name, action, details, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
        (4, "Протечка крана радиатора в главном холле ГУК", "USER", "Камила Б.", "Подтверждено выполнение (5 ★)", "Устранено за 3 ч 30 мин", now.isoformat()),
    )


def _resolve_role_conn(conn: sqlite3.Connection, email: str) -> str:
    clean = _normalize_email(email)
    if clean == CREATOR_ADMIN_EMAIL:
        return "ADMIN"
    row = conn.execute("SELECT role FROM users WHERE email = ?", (clean,)).fetchone()
    if not row:
        return "USER"
    stored = row["role"]
    return stored if stored in ("USER", "STAFF") else "USER"


def register_or_login_user(email: str, full_name: str) -> Dict[str, Any]:
    clean_email = _normalize_email(email)
    if not clean_email or "@" not in clean_email:
        raise ValueError("Введите корректный email")
    clean_name = (full_name or clean_email).strip()[:100]
    now = datetime.now().isoformat()
    with _LOCK:
        conn = _connect()
        try:
            row = conn.execute("SELECT * FROM users WHERE email = ?", (clean_email,)).fetchone()
            if clean_email == CREATOR_ADMIN_EMAIL:
                if row is None:
                    conn.execute(
                        "INSERT INTO users (email, full_name, role, created_at) VALUES (?, ?, 'ADMIN', ?)",
                        (clean_email, clean_name, now),
                    )
                else:
                    conn.execute("UPDATE users SET role = 'ADMIN', full_name = ? WHERE email = ?", (clean_name, clean_email))
                conn.commit()
                return dict(conn.execute("SELECT * FROM users WHERE email = ?", (clean_email,)).fetchone())

            if row is None:
                # New registrations ALWAYS default strictly to USER
                conn.execute(
                    "INSERT INTO users (email, full_name, role, created_at) VALUES (?, ?, 'USER', ?)",
                    (clean_email, clean_name, now),
                )
                conn.commit()
                return dict(conn.execute("SELECT * FROM users WHERE email = ?", (clean_email,)).fetchone())

            # Clamp any non-creator row that somehow had ADMIN back to USER
            user_dict = dict(row)
            if user_dict["role"] not in ("USER", "STAFF"):
                conn.execute("UPDATE users SET role = 'USER' WHERE email = ?", (clean_email,))
                conn.commit()
                user_dict["role"] = "USER"
            return user_dict
        finally:
            conn.close()


def get_user(email: str) -> Optional[Dict[str, Any]]:
    clean = _normalize_email(email)
    with _LOCK:
        conn = _connect()
        try:
            row = conn.execute("SELECT * FROM users WHERE email = ?", (clean,)).fetchone()
            if not row:
                return None
            d = dict(row)
            d["role"] = _resolve_role_conn(conn, clean)
            return d
        finally:
            conn.close()


def get_all_users(actor_email: str) -> List[Dict[str, Any]]:
    if _normalize_email(actor_email) != CREATOR_ADMIN_EMAIL:
        raise PermissionError("Только Администратор может просматривать список пользователей")
    with _LOCK:
        conn = _connect()
        try:
            rows = conn.execute("SELECT * FROM users ORDER BY created_at DESC").fetchall()
            return [dict(r) for r in rows]
        finally:
            conn.close()


def set_user_role(actor_email: str, target_email: str, new_role: str, target_name: str = "") -> None:
    if _normalize_email(actor_email) != CREATOR_ADMIN_EMAIL:
        raise PermissionError("Только Администратор может изменять роли пользователей")
    clean_target = _normalize_email(target_email)
    if clean_target == CREATOR_ADMIN_EMAIL:
        raise PermissionError("Нельзя изменить роль создателя системы")
    if new_role not in ("USER", "STAFF"):
        raise ValueError("Допустимы только роли USER или STAFF")
    now = datetime.now().isoformat()
    with _LOCK:
        conn = _connect()
        try:
            row = conn.execute("SELECT email FROM users WHERE email = ?", (clean_target,)).fetchone()
            if row is None:
                conn.execute(
                    "INSERT INTO users (email, full_name, role, created_at) VALUES (?, ?, ?, ?)",
                    (clean_target, target_name or clean_target, new_role, now),
                )
            else:
                conn.execute("UPDATE users SET role = ? WHERE email = ?", (new_role, clean_target))
            conn.commit()
        finally:
            conn.close()


def get_tickets_for_user(actor_email: str) -> List[Dict[str, Any]]:
    clean = _normalize_email(actor_email)
    with _LOCK:
        conn = _connect()
        try:
            role = _resolve_role_conn(conn, clean)
            if role in ("ADMIN", "STAFF"):
                rows = conn.execute("SELECT * FROM tickets ORDER BY id DESC").fetchall()
            else:
                rows = conn.execute(
                    "SELECT * FROM tickets WHERE lower(author_email) = ? ORDER BY id DESC",
                    (clean,),
                ).fetchall()
            return [dict(r) for r in rows]
        finally:
            conn.close()


def get_tickets() -> List[Dict[str, Any]]:
    with _LOCK:
        conn = _connect()
        try:
            rows = conn.execute("SELECT * FROM tickets ORDER BY id DESC").fetchall()
            return [dict(r) for r in rows]
        finally:
            conn.close()


def get_staff(actor_email: str) -> List[Dict[str, Any]]:
    with _LOCK:
        conn = _connect()
        try:
            role = _resolve_role_conn(conn, actor_email)
            if role not in ("ADMIN", "STAFF"):
                raise PermissionError("Список персонала недоступен для обычного пользователя")
            rows = conn.execute("SELECT * FROM staff ORDER BY full_name").fetchall()
            return [dict(r) for r in rows]
        finally:
            conn.close()


def get_history(actor_email: str) -> List[Dict[str, Any]]:
    if _normalize_email(actor_email) != CREATOR_ADMIN_EMAIL:
        raise PermissionError("История операций доступна только Администратору")
    with _LOCK:
        conn = _connect()
        try:
            rows = conn.execute("SELECT * FROM history ORDER BY id DESC").fetchall()
            return [dict(r) for r in rows]
        finally:
            conn.close()


def get_notifications_for_user(actor_email: str) -> List[Dict[str, Any]]:
    clean = _normalize_email(actor_email)
    with _LOCK:
        conn = _connect()
        try:
            role = _resolve_role_conn(conn, clean)
            if role == "ADMIN":
                rows = conn.execute("SELECT * FROM notifications ORDER BY id DESC").fetchall()
            elif role == "STAFF":
                rows = conn.execute(
                    "SELECT * FROM notifications WHERE target_role = 'STAFF' ORDER BY id DESC"
                ).fetchall()
            else:
                rows = conn.execute(
                    "SELECT * FROM notifications WHERE target_role = 'USER' AND lower(recipient_email) = ? ORDER BY id DESC",
                    (clean,),
                ).fetchall()
            return [dict(r) for r in rows]
        finally:
            conn.close()


def create_ticket(
    kind: str,
    title: str,
    category: str,
    location: str,
    description: str,
    proposed_solution: str,
    expected_effect: str,
    before_photo: str,
    author_name: str,
    author_email: str,
) -> int:
    clean_email = _normalize_email(author_email)
    now = datetime.now()
    hours = 48 if kind == "PROBLEM" else 120
    due = (now + timedelta(hours=hours)).isoformat()
    with _LOCK:
        conn = _connect()
        try:
            cur = conn.execute(
                """
                INSERT INTO tickets (
                    kind, title, category, location, description, proposed_solution, expected_effect,
                    status, priority, deadline_hours, due_at, before_photo, author_name, author_email, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, 'NEW', 'Средний', ?, ?, ?, ?, ?, ?, ?)
                """,
                (kind, title, category, location, description, proposed_solution, expected_effect,
                 hours, due, before_photo, author_name, clean_email, now.isoformat(), now.isoformat()),
            )
            tid = cur.lastrowid
            conn.execute(
                "INSERT INTO history (ticket_id, ticket_title, actor_role, actor_name, action, details, created_at) VALUES (?, ?, 'USER', ?, ?, ?, ?)",
                (tid, title, author_name, "Подана заявка" if kind == "PROBLEM" else "Предложена Kaizen-идея", location, now.isoformat()),
            )
            conn.commit()
            return tid
        finally:
            conn.close()


def assign_ticket(actor_email: str, ticket_id: int, priority: str, assignee_name: str, assignee_dept: str, deadline_hours: int) -> None:
    if _normalize_email(actor_email) != CREATOR_ADMIN_EMAIL:
        raise PermissionError("Только Администратор может назначать исполнителей")
    now = datetime.now()
    due = (now + timedelta(hours=deadline_hours)).isoformat()
    with _LOCK:
        conn = _connect()
        try:
            row = conn.execute("SELECT title, reaction_minutes FROM tickets WHERE id = ?", (ticket_id,)).fetchone()
            if not row:
                return
            reaction = row["reaction_minutes"] or 15
            conn.execute(
                """
                UPDATE tickets SET status='ASSIGNED', priority=?, assignee_name=?, assignee_department=?,
                deadline_hours=?, due_at=?, overdue=0, reaction_minutes=?, updated_at=? WHERE id=?
                """,
                (priority, assignee_name, assignee_dept, deadline_hours, due, reaction, now.isoformat(), ticket_id),
            )
            conn.execute(
                "INSERT INTO history (ticket_id, ticket_title, actor_role, actor_name, action, details, created_at) VALUES (?, ?, 'ADMIN', 'Администратор КазНУ', ?, ?, ?)",
                (ticket_id, row["title"], f"Назначен исполнитель ({priority})", f"{assignee_name}, {deadline_hours}ч", now.isoformat()),
            )
            conn.execute(
                "INSERT INTO notifications (ticket_id, target_role, recipient_email, title, message, unread, created_at) VALUES (?, 'STAFF', '', 'Новая задача', ?, 1, ?)",
                (ticket_id, f"Назначена задача «{row['title']}» ({assignee_name}).", now.isoformat()),
            )
            conn.commit()
        finally:
            conn.close()


def accept_task(actor_email: str, ticket_id: int, staff_name: str) -> None:
    now = datetime.now()
    with _LOCK:
        conn = _connect()
        try:
            role = _resolve_role_conn(conn, actor_email)
            if role not in ("STAFF", "ADMIN"):
                raise PermissionError("Только Персонал может принимать задачи в работу")
            row = conn.execute("SELECT title, assignee_name FROM tickets WHERE id = ?", (ticket_id,)).fetchone()
            if not row:
                return
            exec_name = row["assignee_name"] or staff_name
            conn.execute(
                "UPDATE tickets SET status='IN_PROGRESS', assignee_name=?, updated_at=? WHERE id=?",
                (exec_name, now.isoformat(), ticket_id),
            )
            conn.execute(
                "INSERT INTO history (ticket_id, ticket_title, actor_role, actor_name, action, details, created_at) VALUES (?, ?, ?, ?, 'Принято в работу', '', ?)",
                (ticket_id, row["title"], role, exec_name, now.isoformat()),
            )
            conn.commit()
        finally:
            conn.close()


def report_delay(actor_email: str, ticket_id: int, reason: str) -> None:
    now = datetime.now()
    with _LOCK:
        conn = _connect()
        try:
            role = _resolve_role_conn(conn, actor_email)
            if role not in ("STAFF", "ADMIN"):
                raise PermissionError("Только Персонал может указывать причину задержки")
            row = conn.execute("SELECT title, assignee_name FROM tickets WHERE id = ?", (ticket_id,)).fetchone()
            if not row:
                return
            conn.execute("UPDATE tickets SET delay_reason=?, updated_at=? WHERE id=?", (reason, now.isoformat(), ticket_id))
            conn.execute(
                "INSERT INTO history (ticket_id, ticket_title, actor_role, actor_name, action, details, created_at) VALUES (?, ?, ?, ?, 'Причина задержки', ?, ?)",
                (ticket_id, row["title"], role, row["assignee_name"] or "Персонал", reason, now.isoformat()),
            )
            conn.commit()
        finally:
            conn.close()


def submit_completion(actor_email: str, ticket_id: int, comment: str, after_photo: str) -> None:
    now = datetime.now()
    with _LOCK:
        conn = _connect()
        try:
            role = _resolve_role_conn(conn, actor_email)
            if role not in ("STAFF", "ADMIN"):
                raise PermissionError("Только Персонал может отправлять отчёт «После»")
            row = conn.execute("SELECT title, assignee_name, author_email FROM tickets WHERE id = ?", (ticket_id,)).fetchone()
            if not row:
                return
            conn.execute(
                "UPDATE tickets SET status='ON_REVIEW', completion_comment=?, after_photo=?, resolution_minutes=120, overdue=0, updated_at=? WHERE id=?",
                (comment, after_photo, now.isoformat(), ticket_id),
            )
            conn.execute(
                "INSERT INTO history (ticket_id, ticket_title, actor_role, actor_name, action, details, created_at) VALUES (?, ?, ?, ?, 'Отправлен отчёт «После»', ?, ?)",
                (ticket_id, row["title"], role, row["assignee_name"] or "Исполнитель", comment, now.isoformat()),
            )
            conn.execute(
                "INSERT INTO notifications (ticket_id, target_role, recipient_email, title, message, unread, created_at) VALUES (?, 'USER', ?, 'Отчёт «После» готов', ?, 1, ?)",
                (ticket_id, row["author_email"] or "", f"Проверьте выполнение «{row['title']}» и поставьте оценку 1–5 ★.", now.isoformat()),
            )
            conn.commit()
        finally:
            conn.close()


def confirm_completion(actor_email: str, ticket_id: int, rating: int, feedback: str) -> None:
    clean = _normalize_email(actor_email)
    now = datetime.now()
    with _LOCK:
        conn = _connect()
        try:
            role = _resolve_role_conn(conn, clean)
            row = conn.execute("SELECT title, author_name, author_email FROM tickets WHERE id = ?", (ticket_id,)).fetchone()
            if not row:
                return
            if role != "ADMIN" and _normalize_email(row["author_email"]) != clean:
                raise PermissionError("Вы можете подтверждать только свои заявки")
            conn.execute(
                "UPDATE tickets SET status='COMPLETED', rating=?, rating_feedback=?, overdue=0, updated_at=? WHERE id=?",
                (rating, feedback, now.isoformat(), ticket_id),
            )
            conn.execute(
                "INSERT INTO history (ticket_id, ticket_title, actor_role, actor_name, action, details, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                (ticket_id, row["title"], role, row["author_name"], f"Подтверждено ({rating} ★)", feedback, now.isoformat()),
            )
            conn.commit()
        finally:
            conn.close()


def return_rework(actor_email: str, ticket_id: int, reason: str) -> None:
    clean = _normalize_email(actor_email)
    now = datetime.now()
    with _LOCK:
        conn = _connect()
        try:
            role = _resolve_role_conn(conn, clean)
            row = conn.execute("SELECT title, author_name, author_email FROM tickets WHERE id = ?", (ticket_id,)).fetchone()
            if not row:
                return
            if role != "ADMIN" and _normalize_email(row["author_email"]) != clean:
                raise PermissionError("Вы можете вернуть на доработку только свои заявки")
            conn.execute(
                "UPDATE tickets SET status='REWORK', reopened_count=reopened_count+1, rating_feedback=?, updated_at=? WHERE id=?",
                (reason, now.isoformat(), ticket_id),
            )
            conn.execute(
                "INSERT INTO history (ticket_id, ticket_title, actor_role, actor_name, action, details, created_at) VALUES (?, ?, ?, ?, 'Возвращено на доработку', ?, ?)",
                (ticket_id, row["title"], role, row["author_name"], reason, now.isoformat()),
            )
            conn.commit()
        finally:
            conn.close()


def approve_kaizen(actor_email: str, ticket_id: int, feasibility: str, risk: str, resources: str, assignee_name: str, assignee_dept: str) -> None:
    if _normalize_email(actor_email) != CREATOR_ADMIN_EMAIL:
        raise PermissionError("Только Администратор может одобрять Kaizen-идеи")
    now = datetime.now()
    with _LOCK:
        conn = _connect()
        try:
            row = conn.execute("SELECT title FROM tickets WHERE id = ?", (ticket_id,)).fetchone()
            if not row:
                return
            conn.execute(
                """
                UPDATE tickets SET status='ASSIGNED', feasibility_note=?, risk_level=?, resource_estimate=?,
                assignee_name=?, assignee_department=?, reaction_minutes=20, updated_at=? WHERE id=?
                """,
                (feasibility, risk, resources, assignee_name, assignee_dept, now.isoformat(), ticket_id),
            )
            conn.execute(
                "INSERT INTO history (ticket_id, ticket_title, actor_role, actor_name, action, details, created_at) VALUES (?, ?, 'ADMIN', 'Администратор КазНУ', 'Kaizen-идея одобрена и назначена', ?, ?)",
                (ticket_id, row["title"], assignee_name, now.isoformat()),
            )
            conn.commit()
        finally:
            conn.close()


def reject_kaizen(actor_email: str, ticket_id: int, reason: str, feasibility: str, risk: str) -> None:
    if _normalize_email(actor_email) != CREATOR_ADMIN_EMAIL:
        raise PermissionError("Только Администратор может отклонять Kaizen-идеи")
    now = datetime.now()
    with _LOCK:
        conn = _connect()
        try:
            row = conn.execute("SELECT title FROM tickets WHERE id = ?", (ticket_id,)).fetchone()
            if not row:
                return
            conn.execute(
                """
                UPDATE tickets SET status='REJECTED', rejection_reason=?, feasibility_note=?, risk_level=?,
                overdue=0, reaction_minutes=25, updated_at=? WHERE id=?
                """,
                (reason, feasibility, risk, now.isoformat(), ticket_id),
            )
            conn.execute(
                "INSERT INTO history (ticket_id, ticket_title, actor_role, actor_name, action, details, created_at) VALUES (?, ?, 'ADMIN', 'Администратор КазНУ', 'Kaizen-идея мотивированно отклонена', ?, ?)",
                (ticket_id, row["title"], reason, now.isoformat()),
            )
            conn.commit()
        finally:
            conn.close()


def add_staff(actor_email: str, full_name: str, department: str, specialization: str, phone: str) -> None:
    if _normalize_email(actor_email) != CREATOR_ADMIN_EMAIL:
        raise PermissionError("Только Администратор может добавлять персонал")
    with _LOCK:
        conn = _connect()
        try:
            conn.execute(
                "INSERT INTO staff (full_name, department, specialization, phone, active) VALUES (?, ?, ?, ?, 1)",
                (full_name, department, specialization, phone),
            )
            conn.commit()
        finally:
            conn.close()


def compute_kpi(tickets: List[Dict[str, Any]]) -> Dict[str, str]:
    problems = [t for t in tickets if t["kind"] == "PROBLEM"]
    kaizens = [t for t in tickets if t["kind"] == "KAIZEN"]
    comp_p = sum(1 for t in problems if t["status"] == "COMPLETED")
    impl_k = sum(1 for t in kaizens if t["status"] == "COMPLETED")
    reactions = [t["reaction_minutes"] for t in tickets if t["reaction_minutes"] > 0]
    resolutions = [t["resolution_minutes"] for t in tickets if t["status"] == "COMPLETED" and t["resolution_minutes"] > 0]
    overdue = sum(1 for t in tickets if t["overdue"] == 1 and t["status"] not in ("COMPLETED", "REJECTED"))
    ratings = [t["rating"] for t in tickets if 1 <= t["rating"] <= 5]
    reopened = sum(1 for t in tickets if t["reopened_count"] > 0 or t["status"] == "REWORK")

    return {
        "problems": str(len(problems)),
        "kaizens": str(len(kaizens)),
        "completed_pct": f"{int(comp_p * 100 / len(problems))}%" if problems else "нет данных",
        "implemented_pct": f"{int(impl_k * 100 / len(kaizens))}%" if kaizens else "нет данных",
        "avg_reaction": f"{int(sum(reactions) / len(reactions))} мин" if reactions else "нет данных",
        "avg_resolution": f"{int(sum(resolutions) / len(resolutions) / 60)} ч" if resolutions else "нет данных",
        "overdue_pct": f"{int(overdue * 100 / len(tickets))}%" if tickets else "нет данных",
        "avg_rating": f"{sum(ratings) / len(ratings):.1f} / 5" if ratings else "нет данных",
        "reopened_pct": f"{int(reopened * 100 / len(tickets))}%" if tickets else "нет данных",
    }
