package main

import (
	"crypto/rand"
	_ "embed"
	"encoding/hex"
	"encoding/json"
	"github.com/gorilla/websocket"
	"net"
	"net/http"
	"os"
	"path/filepath"
	"strconv"
	"strings"
	"time"
)

//go:embed index.html
var page string
var dir string

func store(name string, b []byte) error {
	p := filepath.Join(dir, name)
	if e := os.WriteFile(p+".tmp", b, 0600); e != nil {
		return e
	}
	return os.Rename(p+".tmp", p)
}
func erase() bool {
	e := os.Remove(filepath.Join(dir, "session.bin"))
	return e == nil || os.IsNotExist(e)
}
func (s *session) stats() string { return "time-" + strconv.FormatUint(s.auth.ID, 10) + ".json" }
func (s *session) persist() {
	if s.auth.ID != 0 && s.Totals != nil && s.Account != "" {
		b, _ := json.Marshal(s.Totals)
		if store(s.stats(), b) != nil {
			s.BadSave = true
		}
	}
}
func (s *session) action(c command) error {
	switch c.Action {
	case "login":
		if !s.next.IsZero() || s.Ready || s.ws != nil || !s.deadline.IsZero() || len(c.User) > 128 || strings.TrimSpace(c.User) == "" || len(c.Password) > 240 || c.Password == "" {
			return nil
		}
		s.persist()
		if !erase() {
			s.BadSave = true
			return nil
		}
		s.view = view{}
		s.auth = login{User: strings.TrimSpace(c.User)}
		s.keep = 0
		if c.Keep {
			s.keep = 1
		}
		s.pass = []byte(c.Password)
		s.start()
	case "guard":
		if (s.Guard == 2 || s.Guard == 3) && guardCode.MatchString(c.Code) {
			return s.rpc(verify, wire{}.n(1, s.client).f(2, s.auth.ID).s(3, c.Code).n(4, uint64(s.Guard)))
		}
	case "favorite":
		if s.Ready && s.owns(c.ID) && s.Favorites != nil {
			if s.Favorites[c.ID] {
				delete(s.Favorites, c.ID)
			} else {
				s.Favorites[c.ID] = true
			}
			b, _ := json.Marshal(s.Favorites)
			if store("fav-"+s.stats(), b) != nil {
				s.BadSave = true
			}
		}
	case "play":
		if s.Ready && !s.Blocked && s.Wanted == 0 && s.owns(c.ID) {
			s.Wanted = c.ID
			s.Seconds = 0
			return s.play()
		}
	case "stop":
		if s.Wanted != 0 {
			s.Wanted = 0
			s.persist()
			return s.play()
		}
	case "refresh":
		if s.Ready && time.Until(s.syncAt) < 295*time.Second {
			return s.load()
		}
	case "logout":
		s.persist()
		if s.Ready && s.Wanted != 0 {
			s.Wanted = 0
			s.play()
		}
		s.close()
		clear(s.pass)
		*s = session{incoming: s.incoming, gen: s.gen, view: view{Status: "login", BadSave: !erase()}}
	}
	return nil
}
func (s *session) process(ev event) error {
	if ev.gen != s.gen {
		if ev.socket != nil {
			ev.socket.Close()
		}
		return nil
	}
	if ev.err != nil {
		return ev.err
	}
	if ev.socket != nil {
		s.ws = ev.socket
		if e := s.send(9805, nil, wire{}.n(1, 65581)); e != nil {
			return e
		}
		if s.auth.Ticket != "" {
			return s.logon()
		}
		return s.rpc(key, wire{}.s(1, s.auth.User))
	}
	e := decode(ev.p, false, s.receive)
	if s.Ready && s.Totals == nil {
		fav, _ := os.ReadFile(filepath.Join(dir, "fav-"+s.stats()))
		if json.Unmarshal(fav, &s.Favorites) != nil || s.Favorites == nil {
			s.Favorites = map[uint64]bool{}
		}
		b, _ := os.ReadFile(filepath.Join(dir, s.stats()))
		if json.Unmarshal(b, &s.Totals) != nil || s.Totals == nil {
			s.Totals = map[uint64]uint64{}
		}
	}
	return e
}
func serve(host, token string, clients chan *websocket.Conn) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if r.Host != host || r.Method != "GET" {
			http.NotFound(w, r)
			return
		}
		w.Header().Set("Cache-Control", "no-store")
		w.Header().Set("Referrer-Policy", "no-referrer")
		w.Header().Set("Content-Security-Policy", "default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; img-src https://shared.fastly.steamstatic.com; connect-src ws://"+host+" 'self'; frame-ancestors 'none'; form-action 'none'; base-uri 'none'")
		if r.URL.Path == "/deals" && r.Header.Get("X-Reqal") == token {
			deals(w)
			return
		}
		if r.URL.Path == "/" {
			w.Header().Set("Content-Type", "text/html; charset=utf-8")
			w.Write([]byte(page))
			return
		}
		if r.URL.Path != "/ui" || r.Header.Get("Origin") != "http://"+host {
			http.NotFound(w, r)
			return
		}
		u := websocket.Upgrader{}
		ws, e := u.Upgrade(w, r, nil)
		if e != nil {
			return
		}
		ws.SetReadLimit(2048)
		ws.SetReadDeadline(time.Now().Add(5 * time.Second))
		_, p, e := ws.ReadMessage()
		if e != nil || string(p) != token {
			ws.Close()
			return
		}
		ws.SetReadDeadline(time.Time{})
		select {
		case clients <- ws:
		case <-time.After(3 * time.Second):
			ws.Close()
		}
	})
}

type input struct {
	ws  *websocket.Conn
	cmd command
}

func readUI(ws *websocket.Conn, ch chan input) {
	for {
		var c command
		if ws.ReadJSON(&c) != nil {
			ch <- input{ws, command{Action: "closed"}}
			return
		}
		ch <- input{ws, c}
	}
}
func run() error {
	root, e := os.UserCacheDir()
	if e != nil {
		return e
	}
	dir = filepath.Join(root, "ReqaL", "Desktop")
	if e = os.MkdirAll(dir, 0700); e != nil {
		return e
	}
	l, e := net.Listen("tcp4", "127.0.0.1:0")
	if e != nil {
		return e
	}
	defer l.Close()
	b := make([]byte, 32)
	rand.Read(b)
	token := hex.EncodeToString(b)
	host := l.Addr().String()
	clients := make(chan *websocket.Conn)
	server := http.Server{Handler: serve(host, token, clients), ReadHeaderTimeout: 5 * time.Second, IdleTimeout: 10 * time.Second, MaxHeaderBytes: 8192}
	go server.Serve(l)
	defer server.Close()
	if e = launch("http://" + host + "/#" + token); e != nil {
		return e
	}
	s := session{incoming: make(chan event, 16), view: view{Status: "login"}, auth: restore()}
	defer func() {
		s.persist()
		if s.Ready && s.Wanted != 0 {
			s.Wanted = 0
			s.play()
		}
		s.close()
	}()
	commands := make(chan input)
	var ui *websocket.Conn
	exit := time.Now().Add(50 * time.Second)
	timer := time.NewTicker(time.Second)
	defer timer.Stop()
	ticks := 0
	started := false
	var sent []game
	for {
		var err error
		select {
		case w := <-clients:
			if ui != nil {
				ui.Close()
			}
			ui = w
			sent = nil
			go readUI(ui, commands)
			if !started && s.auth.Ticket != "" {
				s.keep = 1
				s.start()
			}
			started = true
		case msg := <-commands:
			if ui != msg.ws {
				continue
			}
			switch msg.cmd.Action {
			case "quit":
				ui.Close()
				return nil
			case "closed":
				ui.Close()
				ui = nil
				exit = time.Now().Add(10 * time.Second)
				continue
			}
			err = s.action(msg.cmd)
		case ev := <-s.incoming:
			err = s.process(ev)
			if err == nil {
				continue
			}
		case now := <-timer.C:
			if ui == nil && now.After(exit) {
				if !started {
					return malformed
				}
				return nil
			}
			err = s.tick(now)
			ticks++
			if ticks%30 == 0 && s.Wanted != 0 {
				s.persist()
			}
		}
		if err != nil {
			s.lost()
		}
		if ui != nil {
			v := s.view
			if len(sent) > 0 && len(v.Games) > 0 && &sent[0] == &v.Games[0] {
				v.Games = nil
			} else {
				sent = v.Games
			}
			ui.SetWriteDeadline(time.Now().Add(3 * time.Second))
			if ui.WriteJSON(v) != nil {
				ui.Close()
				ui = nil
				exit = time.Now().Add(10 * time.Second)
			}
		}
	}
}
func main() {
	if !single() {
		notify("ReqaL zaten açık. / ReqaL is already running.")
		return
	}
	if run() != nil {
		notify("Pencere açılamadı. Microsoft Edge kurulumunu kontrol et. / Could not open the window. Check Microsoft Edge.")
	}
}
