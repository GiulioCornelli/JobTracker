# 🔌 Collegare un assistente AI con MCP

[← Torna al README](../README.md)

MCP è il protocollo con cui gli assistenti AI usano strumenti esterni. Job Tracker ha un proprio
server MCP: una volta collegato, l'assistente legge i tuoi progetti e li aggiorna, entro i permessi
che decidi tu. L'elenco degli strumenti è in
[API.md](API.md#endpoint-del-server-mcp-per-gli-assistenti-ai).

[1. Creare il token](#1-creare-il-token) · [2. Decidere i permessi](#2-decidere-i-permessi) ·
[3. Collegare Claude Code](#claude-code) · [Altri assistenti](#altri-assistenti) ·
[Problemi comuni](#problemi-comuni)

## Prima di iniziare

- Job Tracker deve essere avviato ([INSTALLAZIONE.md](INSTALLAZIONE.md)). `docker compose ps` deve
  mostrare `mcp` come `healthy`.
- L'indirizzo del server MCP è quello dell'app più `/mcp`:

| Dove gira l'app | Indirizzo |
|---|---|
| sul tuo PC | `http://localhost/mcp` |
| su un server | `http://<APP_HOST>/mcp`, con l'`APP_HOST` scritto nel `.env` |

## 1. Creare il token

Il token è la chiave con cui l'assistente entra nell'app. Creane uno per ogni assistente: così nello
storico vedi chi ha fatto cosa e puoi bloccarne uno senza toccare gli altri.

1. Apri l'app e vai in **Impostazioni**, riquadro **Client AI**.
2. Scrivi un nome, per esempio `Claude Code`, e premi **Crea client**.
3. Premi **Copia**. Il token si vede **una volta sola**: se lo perdi, premi **Rigenera**.

Accanto al nome compare la data di scadenza.

> [!WARNING]
> Il token vale come una password. Non incollarlo nella chat con l'assistente, in file condivisi o
> in git. Senza HTTPS viaggia in chiaro nella rete: usalo solo in una rete di cui ti fidi.

## 2. Decidere i permessi

Sempre in **Impostazioni**, riquadro **Permessi delle AI**, scegli un livello per ogni azione:

| Livello | Cosa succede |
|---|---|
| **Consentita** | l'assistente la esegue subito |
| **Su approvazione** | arriva una proposta e decidi tu, dalla pagina **Proposte** del progetto |
| **Vietata** | l'app rifiuta la richiesta |

I permessi valgono per tutti gli assistenti e si possono cambiare in qualsiasi momento. Leggere è
sempre permesso. Cancellare un progetto non è possibile via MCP, qualunque sia il livello.

Anche **caricare un file** richiede il tuo consenso, se non cambi il livello. Approvi vedendo nome,
tipo e dimensione, non il contenuto; il file viene caricato solo dopo.

<h2 id="claude-code"><img src="img/claude.svg" alt="Logo di Claude" width="28" height="28"> 3. Collegare Claude Code</h2>

### Aggiungere il server

Apri un terminale e lancia questa riga **da sola**. Poi incolla il token e premi Invio: mentre
incolli non si vede niente, così il token non resta nella cronologia dei comandi.

```bash
printf 'Token: '; read -rs TOKEN; echo
```

Nello stesso terminale registra il server. Se l'app è su un server, cambia l'indirizzo.

```bash
claude mcp add --transport http --scope user jobtracker http://localhost/mcp --header "Authorization: Bearer $TOKEN"
unset TOKEN
```

`--scope user` lo rende disponibile in tutte le cartelle. Senza, vale solo per quella in cui lanci il
comando. Claude Code salva il token in chiaro nel tuo file `~/.claude.json`.

### Verificare il collegamento

```bash
claude mcp list
```

`jobtracker` deve risultare connesso. Questo dice solo che il server risponde: il token viene
controllato alla prima richiesta.

Per la prova vera **apri una nuova sessione** di Claude Code, perché gli strumenti si caricano
all'avvio, e chiedi:

1. *"Elenca i miei progetti su Job Tracker"*: se li vedi, il token è valido.
2. *"Aggiungi un obiettivo di prova al progetto …"*: con i permessi iniziali deve arrivare una
   **proposta** da approvare nell'app, non un obiettivo già creato.

Dentro Claude Code, il comando `/mcp` mostra lo stato del server e i suoi strumenti.

### Cambiare token o scollegare

```bash
claude mcp remove --scope user jobtracker
```

Per cambiare token, dopo la rimozione ripeti [Aggiungere il server](#aggiungere-il-server). Per
scollegare del tutto, premi anche **Revoca** accanto al client in **Impostazioni**: il token smette
di funzionare subito.

## Altri assistenti

Vanno bene gli assistenti che supportano i server MCP remoti e permettono di impostare un header.
Servono questi dati:

| Impostazione | Valore |
|---|---|
| Tipo di trasporto | HTTP (Streamable HTTP) |
| Indirizzo | `http://<APP_HOST>/mcp` |
| Header | `Authorization: Bearer <token>` |

Gli assistenti che girano sul web devono poter raggiungere l'indirizzo da internet: con un'app su
`localhost` o nella rete di casa non funzionano. Finora è stato provato solo Claude Code.

## Problemi comuni

| Cosa vedi | Cosa fare |
|---|---|
| Il server non risulta connesso | Controlla l'indirizzo e che `docker compose ps` mostri `mcp` come `healthy`. |
| "Token non valido, scaduto o revocato" | In **Impostazioni** premi **Rigenera**, poi registra di nuovo il server con il token nuovo. |
| L'assistente non vede gli strumenti | Chiudi la sessione e aprine una nuova. |
| "Azione vietata dai permessi" | Cambia il livello dell'azione in **Impostazioni**, se vuoi permetterla. |
| L'assistente dice di aver fatto una proposta | La modifica non è ancora avvenuta: approvala nella pagina **Proposte** del progetto. |
