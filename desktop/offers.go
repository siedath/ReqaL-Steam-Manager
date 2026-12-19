package main

import (
	"encoding/json"
	"io"
	"net/http"
	"regexp"
	"strconv"
	"strings"
	"time"
)

var keepGame = regexp.MustCompile("(?i)forever|free.to.keep|permanently|yours to keep")
var excluded = regexp.MustCompile("(?i)free weekend|trial|demo|beta|dlc|steam key|free.to.play|playtest")
var suffix = regexp.MustCompile("(?i) *[(]Steam[)] *(giveaway)? *$")

func deals(w http.ResponseWriter) {
	client := http.Client{Timeout: 12 * time.Second, CheckRedirect: func(*http.Request, []*http.Request) error { return http.ErrUseLastResponse }}
	r, e := client.Get("https://www.gamerpower.com/api/giveaways?platform=steam&type=game")
	if e != nil {
		w.WriteHeader(502)
		return
	}
	defer r.Body.Close()
	var rows []struct{ Title, Description, Platforms, Status, Type, Worth string }
	if r.StatusCode != 201 && r.StatusCode != 204 && (r.StatusCode != 200 || json.NewDecoder(io.LimitReader(r.Body, 1<<20)).Decode(&rows) != nil) {
		w.WriteHeader(502)
		return
	}
	out := []string{}
	for _, g := range rows {
		d := g.Title + " " + g.Description
		price, err := strconv.ParseFloat(strings.TrimPrefix(g.Worth, "$"), 64)
		if g.Status == "Active" && g.Type == "Game" && strings.Contains(g.Platforms, "Steam") && err == nil && price > 0 && strings.HasPrefix(g.Worth, "$") && keepGame.MatchString(d) && !excluded.MatchString(d) && len(g.Title) < 140 {
			out = append(out, strings.TrimSpace(suffix.ReplaceAllString(g.Title, "")))
		}
	}
	w.Header().Set("Content-Type", "application/json")
	json.NewEncoder(w).Encode(out)
}
