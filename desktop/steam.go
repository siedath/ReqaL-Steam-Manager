package main

import (
	"context"
	"encoding/json"
	"github.com/gorilla/websocket"
	"io"
	"math"
	"net/http"
	"regexp"
	"sort"
	"time"
)

type login struct {
	User, Ticket string
	ID           uint64
}
type game struct {
	ID, Minutes uint64
	Name        string
}
type command struct {
	Action, User, Password, Code string
	Keep                         bool
	ID                           uint64
}
type view struct {
	Favorites map[uint64]bool

	Status                                string
	Error, BadSave, Ready, Blocked, Match bool
	Guard                                 int
	Wanted, Seconds, Retries              uint64
	Games                                 []game
	Totals                                map[uint64]uint64
	Account                               string
}
type event struct {
	gen    int
	socket *websocket.Conn
	p      []byte
	err    error
}
type session struct {
	view
	auth                                               login
	pass                                               []byte
	keep                                               uint64
	ws                                                 *websocket.Conn
	incoming                                           chan event
	gen                                                int
	cancel                                             context.CancelFunc
	job, client, sid                                   uint64
	jobs                                               map[uint64]string
	request                                            []byte
	deadline, next, beat, query, syncAt, matched, poll time.Time
	interval, delay                                    time.Duration
}

var allowed = regexp.MustCompile("(?i)^([a-z0-9][a-z0-9-]{0,62}[.])+(steamserver[.]net|steampowered[.]com):443$")
var guardCode = regexp.MustCompile("^[A-Z0-9]{5}$")

func connect(ctx context.Context, gen int, ch chan event, offset uint64) {
	emit := func(ev event) bool {
		ev.gen = gen
		select {
		case ch <- ev:
			return true
		case <-ctx.Done():
			return false
		}
	}
	var dir struct {
		Response struct{ Serverlist []struct{ Endpoint string } }
	}
	req, _ := http.NewRequestWithContext(ctx, "GET", "https://api.steampowered.com/ISteamDirectory/GetCMListForConnect/v1/?cellid=0&cmtype=websockets", nil)
	r, e := (&http.Client{Timeout: 12 * time.Second, CheckRedirect: func(*http.Request, []*http.Request) error { return http.ErrUseLastResponse }}).Do(req)
	if e == nil {
		json.NewDecoder(io.LimitReader(r.Body, 524288)).Decode(&dir)
		r.Body.Close()
	}
	servers := dir.Response.Serverlist
	for i := 0; i < len(servers) && i < 5 && ctx.Err() == nil; i++ {
		host := servers[(int(offset)+i)%len(servers)].Endpoint
		if !allowed.MatchString(host) {
			continue
		}
		w, res, e := (&websocket.Dialer{HandshakeTimeout: 9 * time.Second}).DialContext(ctx, "wss://"+host+"/cmsocket/", nil)
		if e != nil {
			if res != nil {
				res.Body.Close()
			}
			continue
		}
		defer w.Close()
		w.SetReadLimit(16 << 20)
		if !emit(event{socket: w}) {
			return
		}
		for {
			w.SetReadDeadline(time.Now().Add(150 * time.Second))
			k, p, err := w.ReadMessage()
			if err != nil {
				break
			}
			if k == 2 && !emit(event{p: p}) {
				return
			}
		}
		break
	}
	emit(event{err: malformed})
}
func (s *session) close() {
	s.gen++
	if s.cancel != nil {
		s.cancel()
	}
	if s.ws != nil {
		s.ws.Close()
	}
	s.ws = nil
	s.Ready = false
	s.Guard = 0
	s.Match = false
	s.Blocked = false
	s.request = nil
	s.jobs = map[uint64]string{}
	s.next = time.Time{}
	s.deadline = time.Time{}
}
func (s *session) start() {
	s.close()
	s.Status = "connecting"
	s.Error = false
	s.sid = 0
	s.deadline = time.Now().Add(70 * time.Second)
	ctx, cancel := context.WithCancel(context.Background())
	s.cancel = cancel
	go connect(ctx, s.gen, s.incoming, s.Retries)
}
func (s *session) fail(msg string) {
	s.close()
	clear(s.pass)
	s.pass = nil
	s.Status = msg
	s.Error = true
	s.Wanted = 0
}
func (s *session) lost() {
	s.close()
	if s.auth.Ticket == "" {
		s.fail("network")
		return
	}
	s.Retries++
	s.Status = "retry"
	s.next = time.Now().Add(time.Second * time.Duration(min(60, 1<<min(s.Retries, 6))))
}
func (s *session) send(t uint32, h, b wire) error {
	if s.ws == nil {
		return malformed
	}
	s.ws.SetWriteDeadline(time.Now().Add(5 * time.Second))
	return s.ws.WriteMessage(2, frame(t, h, b))
}
func (s *session) header() wire {
	var id uint64
	if s.Ready {
		id = s.auth.ID
	}
	return wire{}.f(1, id).n(2, s.sid)
}
func (s *session) rpc(name string, b wire) error {
	for _, pending := range s.jobs {
		if pending == name {
			return nil
		}
	}
	s.job++
	s.jobs[s.job] = name
	t := uint32(9804)
	if s.Ready {
		t = 151
	}
	return s.send(t, s.header().f(10, s.job).s(12, name+"#1"), b)
}

const (
	key     = "Authentication.GetPasswordRSAPublicKey"
	begin   = "Authentication.BeginAuthSessionViaCredentials"
	verify  = "Authentication.UpdateAuthSessionWithSteamGuardCode"
	poll    = "Authentication.PollAuthSessionStatus"
	library = "Player.GetOwnedGames"
)

func (s *session) logon() error {
	s.Status = "connecting"
	s.Guard = 0
	s.request = nil
	s.deadline = time.Now().Add(35 * time.Second)
	return s.send(5514, wire{}.f(1, 76561197960265728).n(2, 0), wire{}.n(1, 65581).n(5, 1771).s(6, "english").n(7, 16).n(8, s.keep).s(50, s.auth.User).s(96, "ReqaL Windows").n(102, 1).s(108, s.auth.Ticket))
}
func (s *session) load() error {
	s.syncAt = time.Now().Add(5 * time.Minute)
	return s.rpc(library, wire{}.n(1, s.auth.ID).n(2, 1).n(3, 1).n(6, 0).s(7, "english"))
}
func (s *session) play() error {
	s.Match = false
	if !s.Ready || s.Blocked {
		return nil
	}
	if s.Wanted == 0 {
		s.Status = "online"
		return s.send(742, s.header(), nil)
	}
	if !s.owns(s.Wanted) {
		return nil
	}
	s.Status = "waiting"
	s.query = time.Now().Add(3 * time.Second)
	if e := s.send(716, s.header(), wire{}.n(1, 1).n(5, 1).n(7, 1)); e != nil {
		return e
	}
	return s.send(742, s.header(), wire{}.b(1, wire{}.f(2, s.Wanted)))
}
func (s *session) owns(id uint64) bool {
	for _, g := range s.Games {
		if g.ID == id {
			return true
		}
	}
	return false
}
func (s *session) receive(t uint32, h, a fields) error {
	switch t {
	case 757:
		switch a.n[1] {
		case 2, 3, 10, 16, 20, 35, 36, 37, 48:
			return malformed
		}
		s.fail("ended")
	case 9600:
		was := s.Blocked
		s.Blocked = a.n[2] != 0
		if s.Blocked {
			s.Match = false
			s.Status = "blocked"
		} else if was && s.Ready {
			return s.play()
		}
	case 766:
		if !s.Ready || s.Blocked || s.Wanted == 0 {
			return nil
		}
		for _, p := range a.items {
			f, e := parse(p)
			if e != nil || f.n[1] != s.auth.ID {
				continue
			}
			id := f.n[3]
			if id == 0 {
				id = f.n[56] & 0xffffff
			}
			state, has := f.n[2]
			s.Match = id == s.Wanted && (!has || state != 0 && state != 7)
			s.Status = "waiting"
			if s.Match {
				s.matched = time.Now()
				s.Status = "playing"
			}
		}
	case 751:
		if s.Ready {
			return nil
		}
		if a.n[1] != 1 {
			switch a.n[1] {
			case 2, 3, 10, 16, 20, 35, 36, 37, 48:
				return malformed
			}
			s.fail("expired")
			erase()
			return nil
		}
		if h.n[1] == 0 || h.n[1] != s.auth.ID || s.auth.Ticket == "" {
			s.fail("expired")
			return nil
		}
		s.sid = h.n[2]
		s.Ready = true
		s.Account = s.auth.User
		s.Retries = 0
		s.Status = "loading"
		s.deadline = time.Now().Add(40 * time.Second)
		if s.keep == 1 {
			s.BadSave = save(s.auth) != nil
		}
		s.interval = time.Duration(a.n[3]) * time.Second
		if s.interval < time.Second || s.interval > 120*time.Second {
			s.interval = 15 * time.Second
		}
		s.beat = time.Now().Add(s.interval)
		return s.load()
	case 147:
		job := s.jobs[h.n[11]]
		delete(s.jobs, h.n[11])
		if job == "" || s.Ready && job != library {
			return nil
		}
		if code, ok := h.n[13]; ok && code != 1 {
			if job == library {
				s.deadline = time.Time{}
				if s.Wanted != 0 && !s.Match {
					return malformed
				}
				s.Status = "listError"
				s.syncAt = time.Now().Add(time.Minute)
				return nil
			}
			if job == verify && (code == 88 || code == 65 || code == 71) {
				s.Status = "badCode"
				return nil
			}
			s.fail("rejected")
			return nil
		}
		switch job {
		case key:
			b, e := credentials(s.auth.User, s.pass, a, s.keep)
			s.pass = nil
			if e != nil {
				s.fail("rejected")
				return nil
			}
			return s.rpc(begin, b)
		case begin:
			s.client = a.n[1]
			s.request = a.b[2]
			s.auth.ID = a.n[5]
			if s.client == 0 || len(s.request) == 0 || s.auth.ID == 0 {
				return malformed
			}
			modes := map[uint64]bool{}
			for _, p := range a.methods {
				f, e := parse(p)
				if e == nil {
					modes[f.n[1]] = true
				}
			}
			for _, m := range []int{3, 2, 4, 5, 1} {
				if modes[uint64(m)] {
					s.Guard = m
					break
				}
			}
			if s.Guard == 0 {
				s.fail("rejected")
				return nil
			}
			s.Status = "guard"
			s.deadline = time.Now().Add(4 * time.Minute)
			s.delay = time.Duration(math.Float32frombits(uint32(a.n[3]))*1000) * time.Millisecond
			s.delay = max(2*time.Second, min(s.delay, 15*time.Second))
			s.poll = time.Now().Add(s.delay)
		case verify:
			s.Guard = 1
			s.Status = "guard"
		case poll:
			if a.n[1] != 0 {
				s.client = a.n[1]
			}
			s.poll = time.Now().Add(s.delay)
			if len(a.b[3]) != 0 {
				s.auth.Ticket = string(a.b[3])
				if len(a.b[6]) != 0 {
					s.auth.User = string(a.b[6])
				}
				s.jobs = map[uint64]string{}
				return s.logon()
			}
		case library:
			first := !s.deadline.IsZero()
			s.deadline = time.Time{}
			games := []game{}
			seen := map[uint64]bool{}
			for _, p := range a.items {
				f, e := parse(p)
				id := f.n[1]
				if e == nil && id > 0 && id < 1<<31 && !seen[id] && len(f.b[2]) > 0 {
					seen[id] = true
					games = append(games, game{id, f.n[4], string(f.b[2])})
				}
			}
			sort.SliceStable(games, func(i, j int) bool { return games[i].Minutes > games[j].Minutes })
			s.Games = games
			if s.Blocked {
				s.Status = "blocked"
			} else if s.Wanted == 0 {
				s.Status = "online"
			} else if !seen[s.Wanted] {
				s.Wanted = 0
				return s.play()
			} else if first {
				return s.play()
			}
		}
	}
	return nil
}
func (s *session) tick(now time.Time) error {
	if !s.next.IsZero() && !now.Before(s.next) {
		s.start()
		return nil
	}
	if !s.deadline.IsZero() && now.After(s.deadline) {
		return malformed
	}
	if len(s.request) > 0 && now.After(s.poll) {
		s.poll = now.Add(s.delay)
		return s.rpc(poll, wire{}.n(1, s.client).b(2, s.request))
	}
	if !s.Ready {
		return nil
	}
	if s.Match && now.Sub(s.matched) > 90*time.Second {
		s.Match = false
		s.Status = "waiting"
	}
	if s.Match && s.Wanted != 0 && !s.Blocked {
		s.Seconds++
		s.Totals[s.Wanted]++
	}
	if !now.Before(s.beat) {
		s.beat = now.Add(s.interval)
		if e := s.send(703, s.header(), nil); e != nil {
			return e
		}
	}
	if now.After(s.syncAt) {
		for _, j := range s.jobs {
			if j == library {
				return malformed
			}
		}
		return s.load()
	}
	if !s.Blocked && s.Wanted != 0 && now.After(s.query) {
		s.query = now.Add(30 * time.Second)
		return s.send(815, s.header(), wire{}.n(1, 257).f(2, s.auth.ID))
	}
	return nil
}
