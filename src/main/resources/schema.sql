CREATE TABLE IF NOT EXISTS app_user (
                                        id            BIGSERIAL    PRIMARY KEY,
                                        username      VARCHAR(64)  UNIQUE NOT NULL,
                                        email         VARCHAR(128) UNIQUE NOT NULL,
                                        password_hash VARCHAR(255) NOT NULL,
                                        role          VARCHAR(32)  NOT NULL DEFAULT 'GOSC'
                                            CHECK (role IN ('ADMIN','DRUZYNOWY','KADROWICZ','ZASTEPOWY','HARCERZ','RODZIC','GOSC')),
                                        enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
                                        created_at    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
                                        updated_at    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now()
);


CREATE TABLE IF NOT EXISTS wydarzenie (
                                          id               BIGSERIAL    PRIMARY KEY,
                                          tytul            VARCHAR(200) NOT NULL,
                                          opis             TEXT,
                                          typ_akcji        VARCHAR(32)  NOT NULL
                                              CHECK (typ_akcji IN ('ZBIORKA_DRUZYNY','BIWAK','ZIMOWISKO','OBOS','AKCJA_ZZ','INNE')),
                                          data_rozpoczecia TIMESTAMP WITH TIME ZONE NOT NULL,
                                          data_zakonczenia TIMESTAMP WITH TIME ZONE NOT NULL,
                                          miejsce          VARCHAR(255),
                                          informator_tekst TEXT,
                                          zgoda_wymagana   BOOLEAN NOT NULL DEFAULT FALSE,
                                          utworzone_przez  BIGINT  NOT NULL REFERENCES app_user(id) ON DELETE RESTRICT,
                                          created_at       TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
                                          CONSTRAINT chk_daty_wydarzenia CHECK (data_zakonczenia >= data_rozpoczecia)
);

CREATE INDEX IF NOT EXISTS idx_wydarzenie_start ON wydarzenie (data_rozpoczecia);

CREATE TABLE IF NOT EXISTS uczestnictwo_wydarzenie (
                                                       id                BIGSERIAL   PRIMARY KEY,
                                                       wydarzenie_id     BIGINT NOT NULL REFERENCES wydarzenie(id)  ON DELETE CASCADE,
                                                       user_id           BIGINT NOT NULL REFERENCES app_user(id)    ON DELETE CASCADE,
                                                       status_obecnosci  VARCHAR(24) NOT NULL DEFAULT 'NIEPOTWIERDZONE'
                                                           CHECK (status_obecnosci IN ('POTWIERDZONE','NIEOBECNY','NIEPOTWIERDZONE')),
                                                       zgoda_dostarczona BOOLEAN NOT NULL DEFAULT FALSE,
                                                       updated_at        TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
                                                       CONSTRAINT uq_user_wydarzenie UNIQUE (wydarzenie_id, user_id)
);


CREATE TABLE IF NOT EXISTS blok_czasowy (
                                            id                BIGSERIAL    PRIMARY KEY,
                                            wydarzenie_id     BIGINT NOT NULL REFERENCES wydarzenie(id)  ON DELETE CASCADE,
                                            nazwa_bloku       VARCHAR(200) NOT NULL,
                                            opis              TEXT,
                                            szczegoly         TEXT,
                                            priorytet         VARCHAR(16)  NOT NULL DEFAULT 'NORMALNY'
                                                CHECK (priorytet IN ('NISKI','NORMALNY','WYSOKI','KRYTYCZNY')),
                                            odpowiedzialny_id BIGINT REFERENCES app_user(id) ON DELETE SET NULL,
                                            termin_oddania    TIMESTAMP WITH TIME ZONE,
                                            czas_start        TIMESTAMP WITH TIME ZONE,
                                            czas_koniec       TIMESTAMP WITH TIME ZONE,
                                            created_at        TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
                                            updated_at        TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
                                            CONSTRAINT chk_blok_sloty CHECK (czas_koniec IS NULL OR czas_koniec >= czas_start)
);

CREATE INDEX IF NOT EXISTS idx_blok_wydarzenie ON blok_czasowy (wydarzenie_id);


CREATE TABLE IF NOT EXISTS konspekt_zajec (
                                              id                 BIGSERIAL    PRIMARY KEY,
                                              blok_id            BIGINT REFERENCES blok_czasowy(id) ON DELETE SET NULL,
                                              wydarzenie_id      BIGINT NOT NULL REFERENCES wydarzenie(id) ON DELETE CASCADE,
                                              autor_id           BIGINT NOT NULL REFERENCES app_user(id)   ON DELETE RESTRICT,
                                              tytul              VARCHAR(200) NOT NULL,
                                              cel_zajec          TEXT,
                                              przebieg           TEXT,
                                              materialy_tekst    TEXT,
                                              status             VARCHAR(16)  NOT NULL DEFAULT 'OCZEKUJACY'
                                                  CHECK (status IN ('OCZEKUJACY','ZATWIERDZONY','DO_POPRAWY')),
                                              uwagi_weryfikatora TEXT,
                                              created_at         TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
                                              updated_at         TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now()
);


CREATE TABLE IF NOT EXISTS material_dodatkowy (
                                                  id                    BIGSERIAL   PRIMARY KEY,
                                                  blok_id               BIGINT REFERENCES blok_czasowy(id)   ON DELETE SET NULL,
                                                  konspekt_id           BIGINT REFERENCES konspekt_zajec(id)  ON DELETE SET NULL,
                                                  typ                   VARCHAR(16) NOT NULL
                                                      CHECK (typ IN ('MAPA','KOD_QR','QUIZ','INNY')),
                                                  tytul                 VARCHAR(200),
                                                  mapa_lokalizacja      VARCHAR(255),
                                                  mapa_zoom             INTEGER DEFAULT 15,
                                                  qr_zawartosc          TEXT,
                                                  qr_opis               TEXT,
                                                  quiz_json             TEXT,
                                                  tresc                 TEXT,
                                                  wygenerowany_przez_id BIGINT REFERENCES app_user(id) ON DELETE SET NULL,
                                                  created_at            TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now()
);

ALTER TABLE blok_czasowy ADD COLUMN IF NOT EXISTS szczegoly TEXT;

ALTER TABLE blok_czasowy
    ADD COLUMN IF NOT EXISTS termin_oddania TIMESTAMP WITH TIME ZONE;



ALTER TABLE blok_czasowy ADD COLUMN IF NOT EXISTS status VARCHAR(24) NOT NULL DEFAULT 'DO_ZROBIENIA';
ALTER TABLE blok_czasowy ADD COLUMN IF NOT EXISTS kolejnosc INTEGER NOT NULL DEFAULT 0;

ALTER TABLE blok_czasowy DROP CONSTRAINT IF EXISTS chk_blok_status;
ALTER TABLE blok_czasowy
    ADD CONSTRAINT chk_blok_status
        CHECK (status IN ('DO_ZROBIENIA', 'W_TRAKCIE', 'PRAWIE', 'SKONCZONE', 'DO_SPRAWDZENIA'));

ALTER TABLE wydarzenie ADD COLUMN IF NOT EXISTS google_uid VARCHAR(512);
ALTER TABLE wydarzenie ADD COLUMN IF NOT EXISTS wymaga_doprecyzowania BOOLEAN NOT NULL DEFAULT FALSE;
CREATE UNIQUE INDEX IF NOT EXISTS uq_wydarzenie_google_uid
    ON wydarzenie (google_uid) WHERE google_uid IS NOT NULL;

CREATE TABLE IF NOT EXISTS dokument_druzyny (
                                                id BIGSERIAL PRIMARY KEY,
                                                tytul VARCHAR(300) NOT NULL,
                                                tresc_html TEXT NOT NULL DEFAULT '',
                                                typ VARCHAR(40)  NOT NULL DEFAULT 'INNY'
                                                    CHECK (typ IN (
                                                                   'PLAN_PRACY','CHARAKTERYSTYKA','INFORMATOR','SPRAWOZDANIE','INNY')),
                                                utworzony_przez   BIGINT NOT NULL REFERENCES app_user(id) ON DELETE RESTRICT,
                                                created_at        TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
                                                updated_at        TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_dokument_druzyny_typ
    ON dokument_druzyny (typ);

CREATE INDEX IF NOT EXISTS idx_dokument_druzyny_created
    ON dokument_druzyny (created_at DESC);





CREATE TABLE IF NOT EXISTS zastep (
                                      id BIGSERIAL PRIMARY KEY,
                                      nazwa VARCHAR(150) NOT NULL UNIQUE,
                                      lista_obrzedow TEXT,
                                      termin_zbiorek TEXT,
                                      lista_zrealizowanych_zbiorek TEXT,

                                      utworzono TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);



ALTER TABLE app_user
    ADD COLUMN IF NOT EXISTS imie VARCHAR(100),
    ADD COLUMN IF NOT EXISTS miano VARCHAR(100),
    ADD COLUMN IF NOT EXISTS nazwisko VARCHAR(100),
    ADD COLUMN IF NOT EXISTS stopien VARCHAR(100),
    ADD COLUMN IF NOT EXISTS funkcja_w_druzynie VARCHAR(150),
    ADD COLUMN IF NOT EXISTS rodzic_id BIGINT,
    ADD COLUMN IF NOT EXISTS przelozony_id BIGINT,
    ADD COLUMN IF NOT EXISTS zastep_id BIGINT,
    ADD COLUMN IF NOT EXISTS charakterystyka_harcerza_id BIGINT,
    ADD COLUMN IF NOT EXISTS oplacone_skladki BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE app_user
    DROP CONSTRAINT IF EXISTS fk_user_rodzic,
    ADD CONSTRAINT fk_user_rodzic
        FOREIGN KEY (rodzic_id) REFERENCES app_user(id) ON DELETE SET NULL;

ALTER TABLE app_user
    DROP CONSTRAINT IF EXISTS fk_user_przelozony,
    ADD CONSTRAINT fk_user_przelozony
        FOREIGN KEY (przelozony_id) REFERENCES app_user(id) ON DELETE SET NULL;

ALTER TABLE app_user
    DROP CONSTRAINT IF EXISTS fk_user_zastep,
    ADD CONSTRAINT fk_user_zastep
        FOREIGN KEY (zastep_id) REFERENCES zastep(id) ON DELETE SET NULL;

CREATE INDEX IF NOT EXISTS idx_user_zastep
    ON app_user(zastep_id);

CREATE INDEX IF NOT EXISTS idx_user_rodzic
    ON app_user(rodzic_id);

CREATE INDEX IF NOT EXISTS idx_user_przelozony
    ON app_user(przelozony_id);



CREATE TABLE IF NOT EXISTS proba_na_stopien (
                                                id BIGSERIAL PRIMARY KEY,harcerz_id BIGINT NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
                                                opiekun_id BIGINT REFERENCES app_user(id) ON DELETE SET NULL,
                                                stopien VARCHAR(100) NOT NULL,data_utworzenia TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                                przewidywany_termin_zakonczenia DATE,uwagi_opiekuna TEXT,ukonczona BOOLEAN NOT NULL DEFAULT FALSE,data_ukonczenia DATE);

CREATE INDEX IF NOT EXISTS idx_proba_harcerz ON proba_na_stopien(harcerz_id);
CREATE INDEX IF NOT EXISTS idx_proba_opiekun ON proba_na_stopien(opiekun_id);

CREATE TABLE IF NOT EXISTS zadanie_na_probe (
                                                id BIGSERIAL PRIMARY KEY,proba_id BIGINT NOT NULL REFERENCES proba_na_stopien(id) ON DELETE CASCADE,
                                                rodzaj_zadania VARCHAR(150),tresc_zadania TEXT NOT NULL,wyznacznik_realizacji TEXT,
                                                przewidywany_termin DATE,ukonczone BOOLEAN NOT NULL DEFAULT FALSE,zgloszone_do_zatwierdzenia BOOLEAN NOT NULL DEFAULT FALSE,
                                                zatwierdzone BOOLEAN NOT NULL DEFAULT FALSE);


CREATE TABLE IF NOT EXISTS zadanie_probe_osoba (
                                                   zadanie_id BIGINT NOT NULL REFERENCES zadanie_na_probe(id) ON DELETE CASCADE,
                                                   user_id BIGINT NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,PRIMARY KEY (zadanie_id, user_id));

CREATE INDEX IF NOT EXISTS idx_zadanie_proba ON zadanie_na_probe(proba_id);

CREATE TABLE IF NOT EXISTS sprawnosc (
                                         id BIGSERIAL PRIMARY KEY,liczba_gwiazdek INTEGER NOT NULL DEFAULT 0, nazwa VARCHAR(200) NOT NULL UNIQUE,
                                         dzial VARCHAR(150), wzor_do_wyszycia TEXT, zadania_do_zrealizowania TEXT);


CREATE TABLE IF NOT EXISTS sprawnosc_powiazanie (
                                                    sprawnosc_id BIGINT NOT NULL REFERENCES sprawnosc(id) ON DELETE CASCADE,
                                                    powiazana_sprawnosc_id BIGINT NOT NULL REFERENCES sprawnosc(id) ON DELETE CASCADE,
                                                    PRIMARY KEY (sprawnosc_id, powiazana_sprawnosc_id),CHECK (sprawnosc_id <> powiazana_sprawnosc_id));

CREATE TABLE IF NOT EXISTS uzytkownik_sprawnosc (
                                                    id BIGSERIAL PRIMARY KEY,user_id BIGINT NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
                                                    sprawnosc_id BIGINT NOT NULL REFERENCES sprawnosc(id) ON DELETE CASCADE,przyznal_id BIGINT
                                                                                            REFERENCES app_user(id) ON DELETE SET NULL,data_przyznania DATE DEFAULT CURRENT_DATE,UNIQUE(user_id, sprawnosc_id));

CREATE INDEX IF NOT EXISTS idx_uzytkownik_sprawnosc
    ON uzytkownik_sprawnosc(user_id);


CREATE TABLE IF NOT EXISTS pomysl_z_koszyka (
                                                id BIGSERIAL PRIMARY KEY, priorytet INTEGER DEFAULT 0,dziedzina VARCHAR(150),
                                                dzial VARCHAR(150),autor_id BIGINT REFERENCES app_user(id) ON DELETE SET NULL,
                                                temat VARCHAR(250) NOT NULL,tresc TEXT,przewidywany_czas INTEGER,zalecany_okres VARCHAR(150),
                                                utworzono TIMESTAMP DEFAULT CURRENT_TIMESTAMP);

CREATE TABLE IF NOT EXISTS pomysl_sprawnosc (
                                                pomysl_id BIGINT NOT NULL REFERENCES pomysl_z_koszyka(id) ON DELETE CASCADE,sprawnosc_id BIGINT NOT NULL
        REFERENCES sprawnosc(id) ON DELETE CASCADE,PRIMARY KEY (pomysl_id, sprawnosc_id));


CREATE TABLE IF NOT EXISTS blok_podrzedny (
                                              id BIGSERIAL PRIMARY KEY,nazwa VARCHAR(200) NOT NULL,czas_trwania INTEGER,
                                              tresc TEXT,link_qr TEXT,utworzono TIMESTAMP DEFAULT CURRENT_TIMESTAMP);


ALTER TABLE dokument_druzyny
    ADD COLUMN IF NOT EXISTS termin_oddania DATE,
    ADD COLUMN IF NOT EXISTS dokument_odnosnika_id BIGINT;



CREATE TABLE IF NOT EXISTS magazyn (
                                       id BIGSERIAL PRIMARY KEY,

                                       kwatermistrz_id BIGINT
                                           REFERENCES app_user(id) ON DELETE SET NULL,

                                       nazwa VARCHAR(200),

                                       utworzono TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);


CREATE TABLE IF NOT EXISTS magazyn_klucz (
                                             magazyn_id BIGINT NOT NULL
                                                 REFERENCES magazyn(id) ON DELETE CASCADE,

                                             user_id BIGINT NOT NULL
                                                 REFERENCES app_user(id) ON DELETE CASCADE,

                                             PRIMARY KEY (magazyn_id, user_id)
);



CREATE TABLE IF NOT EXISTS przedmiot_magazynowy (
                                                    id BIGSERIAL PRIMARY KEY,

                                                    magazyn_id BIGINT
                                                                       REFERENCES magazyn(id) ON DELETE SET NULL,

                                                    nazwa VARCHAR(200) NOT NULL,

                                                    kategoria VARCHAR(150),

                                                    opis_miejsca TEXT,

                                                    utworzono TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_przedmiot_magazyn
    ON przedmiot_magazynowy(magazyn_id);



CREATE TABLE IF NOT EXISTS rozkaz (
                                      id BIGSERIAL PRIMARY KEY,

                                      tworca_id BIGINT
                                          REFERENCES app_user(id) ON DELETE SET NULL,

                                      data_utworzenia DATE DEFAULT CURRENT_DATE,

                                      jednostka VARCHAR(200),

                                      numer_rozkazu VARCHAR(100),

                                      miejsce VARCHAR(200),

                                      preambula TEXT,

                                      podpis_instruktora TEXT,

                                      utworzono TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS rozkaz_kategoria (
                                                id BIGSERIAL PRIMARY KEY,

                                                rozkaz_id BIGINT NOT NULL
                                                    REFERENCES rozkaz(id) ON DELETE CASCADE,

                                                nazwa VARCHAR(200) NOT NULL,

                                                tresc TEXT,

                                                kolejnosc INTEGER DEFAULT 0
);

CREATE TABLE IF NOT EXISTS rozkaz_sprawnosc (
                                                rozkaz_id BIGINT NOT NULL
                                                    REFERENCES rozkaz(id) ON DELETE CASCADE,

                                                sprawnosc_id BIGINT NOT NULL
                                                    REFERENCES sprawnosc(id) ON DELETE CASCADE,

                                                PRIMARY KEY (rozkaz_id, sprawnosc_id)
);

CREATE TABLE IF NOT EXISTS rozkaz_ukonczona_proba (
                                                      rozkaz_id BIGINT NOT NULL
                                                          REFERENCES rozkaz(id) ON DELETE CASCADE,

                                                      proba_id BIGINT NOT NULL
                                                          REFERENCES proba_na_stopien(id) ON DELETE CASCADE,

                                                      PRIMARY KEY (rozkaz_id, proba_id)
);





CREATE TABLE IF NOT EXISTS charakterystyka_harcerza (
                                                        id              BIGSERIAL PRIMARY KEY,
                                                        harcerz_id      BIGINT NOT NULL UNIQUE REFERENCES app_user(id) ON DELETE CASCADE,
                                                        tresc           TEXT,
                                                        mocne_strony    TEXT,
                                                        slabe_strony    TEXT,
                                                        zalecenia       TEXT,
                                                        utworzona_przez BIGINT REFERENCES app_user(id) ON DELETE SET NULL,
                                                        created_at      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
                                                        updated_at      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now()
);

ALTER TABLE app_user
    DROP CONSTRAINT IF EXISTS fk_user_charakterystyka,
    ADD CONSTRAINT fk_user_charakterystyka
        FOREIGN KEY (charakterystyka_harcerza_id) REFERENCES charakterystyka_harcerza(id) ON DELETE SET NULL;


CREATE TABLE IF NOT EXISTS zgoda_czlonkowska (
                                                 id          BIGSERIAL PRIMARY KEY,
                                                 harcerz_id  BIGINT NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
                                                 typ         VARCHAR(40) NOT NULL
                                                     CHECK (typ IN ('CZLONKOWSKA','RODO','WIZERUNEK','MEDYCZNA','INNA')),
                                                 tresc       TEXT,
                                                 plik_url    VARCHAR(500),
                                                 dostarczona BOOLEAN NOT NULL DEFAULT FALSE,
                                                 data_dostarczenia DATE,
                                                 created_at  TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_zgoda_harcerz ON zgoda_czlonkowska(harcerz_id);


CREATE TABLE IF NOT EXISTS historia_przynaleznosci (
                                                       id          BIGSERIAL PRIMARY KEY,
                                                       harcerz_id  BIGINT NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
                                                       typ_zdarzenia VARCHAR(40) NOT NULL
                                                           CHECK (typ_zdarzenia IN ('DOLACZENIE','ZMIANA_ZASTEPU','ZMIANA_FUNKCJI','ZMIANA_STOPNIA','ODEJSCIE','POWROT')),
                                                       opis        TEXT,
                                                       data_zdarzenia DATE NOT NULL DEFAULT CURRENT_DATE,
                                                       utworzono   TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_historia_harcerz ON historia_przynaleznosci(harcerz_id);


CREATE TABLE IF NOT EXISTS powiadomienie (
                                             id              BIGSERIAL PRIMARY KEY,
                                             odbiorca_id     BIGINT NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
                                             typ             VARCHAR(40) NOT NULL
                                                 CHECK (typ IN ('PRZYPOMNIENIE_PROBA', 'PRZYPOMNIENIE_WYDARZENIE', 'WIADOMOSC')),
                                             tytul           VARCHAR(200) NOT NULL,
                                             tresc           TEXT,
                                             powiazanie_typ  VARCHAR(40),
                                             powiazanie_id   BIGINT,
                                             klucz           VARCHAR(180),
                                             przeczytane     BOOLEAN NOT NULL DEFAULT FALSE,
                                             utworzono       TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_powiadomienie_klucz
    ON powiadomienie (odbiorca_id, klucz) WHERE klucz IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_powiadomienie_odbiorca
    ON powiadomienie (odbiorca_id, przeczytane, utworzono DESC);


ALTER TABLE zastep
    ADD COLUMN IF NOT EXISTS lista_obrzedow TEXT,
    ADD COLUMN IF NOT EXISTS termin_zbiorek TEXT,
    ADD COLUMN IF NOT EXISTS lista_zrealizowanych_zbiorek TEXT;

CREATE TABLE IF NOT EXISTS pomysl_zastep (
                                             pomysl_id BIGINT NOT NULL REFERENCES pomysl_z_koszyka(id) ON DELETE CASCADE,
                                             zastep_id BIGINT NOT NULL REFERENCES zastep(id) ON DELETE CASCADE,
                                             PRIMARY KEY (pomysl_id, zastep_id)
);

ALTER TABLE zastep
    ADD COLUMN IF NOT EXISTS utworzono TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;

ALTER TABLE zastep ADD COLUMN IF NOT EXISTS zdjecie TEXT;
ALTER TABLE zastep ADD COLUMN IF NOT EXISTS zastepowy_id BIGINT;

ALTER TABLE zastep DROP CONSTRAINT IF EXISTS fk_zastep_zastepowy;
ALTER TABLE zastep
    ADD CONSTRAINT fk_zastep_zastepowy
        FOREIGN KEY (zastepowy_id) REFERENCES app_user(id) ON DELETE SET NULL;





CREATE TABLE IF NOT EXISTS magazyn (
                                       id BIGSERIAL PRIMARY KEY,
                                       kwatermistrz_id BIGINT
                                           REFERENCES app_user(id) ON DELETE SET NULL,
                                       nazwa VARCHAR(200),
                                       utworzono TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS magazyn_klucz (
                                             magazyn_id BIGINT NOT NULL
                                                 REFERENCES magazyn(id) ON DELETE CASCADE,
                                             user_id BIGINT NOT NULL
                                                 REFERENCES app_user(id) ON DELETE CASCADE,
                                             PRIMARY KEY (magazyn_id, user_id)
);

CREATE TABLE IF NOT EXISTS magazyn_kategoria (
                                                 id BIGSERIAL PRIMARY KEY,
                                                 nazwa VARCHAR(150) NOT NULL,
                                                 utworzono TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_magazyn_kategoria_nazwa
    ON magazyn_kategoria (LOWER(nazwa));

CREATE TABLE IF NOT EXISTS przedmiot_magazynowy (
                                                    id BIGSERIAL PRIMARY KEY,
                                                    magazyn_id BIGINT
                                                                       REFERENCES magazyn(id) ON DELETE SET NULL,
                                                    nazwa VARCHAR(200) NOT NULL,
                                                    kategoria VARCHAR(150),
                                                    opis_miejsca TEXT,
                                                    szacowana_wartosc NUMERIC(12, 2),
                                                    utworzono TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_przedmiot_magazyn
    ON przedmiot_magazynowy(magazyn_id);

CREATE INDEX IF NOT EXISTS idx_przedmiot_kategoria
    ON przedmiot_magazynowy(magazyn_id, kategoria);

ALTER TABLE app_user
    ADD COLUMN IF NOT EXISTS telefon VARCHAR(40),
    ADD COLUMN IF NOT EXISTS telefon_awaryjny VARCHAR(40);