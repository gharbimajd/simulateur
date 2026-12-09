(function () {
  'use strict';

  const $ = (id) => document.getElementById(id);
  const DUREE = 20;                 // durée d'une question côté serveur (secondes)
  const PAS_MS = 700;               // fréquence de rafraîchissement
  const PHASES = {
    ATTENTE: 'En attente des joueurs',
    QUESTION: 'Question en cours',
    CORRECTION: 'Correction',
    TERMINEE: 'Partie terminée'
  };

  let session = null;               // { code, id, pseudo }
  let minuteur = null;
  let enCours = false;              // évite deux rafraîchissements en même temps
  let echecs = 0;                   // échecs réseau consécutifs
  let numAffiche = 0;               // numéro de la question dessinée à l'écran
  let reponses = {};                // numéro -> { choix, acceptee }

  // ---------- appels au serveur ----------

  async function api(chemin, params, methode) {
    methode = methode || 'POST';
    const qs = new URLSearchParams(params || {}).toString();
    let url = '/api/' + chemin;
    const options = { method: methode };
    if (methode === 'GET') {
      if (qs) url += '?' + qs;
    } else {
      options.body = qs;
      options.headers = { 'Content-Type': 'application/x-www-form-urlencoded' };
    }
    const rep = await fetch(url, options);   // échec réseau : TypeError
    let data = {};
    try { data = await rep.json(); } catch (e) { /* corps vide */ }
    if (!rep.ok) {
      const err = new Error(data.erreur || 'Erreur ' + rep.status);
      err.api = true;                        // erreur renvoyée par le serveur
      throw err;
    }
    return data;
  }

  // ---------- stockage de session (pour survivre à un rechargement) ----------

  function sauver() {
    try { sessionStorage.setItem('quiz', JSON.stringify(session)); } catch (e) { /* ignoré */ }
  }
  function lireSauvegarde() {
    try { return JSON.parse(sessionStorage.getItem('quiz')); } catch (e) { return null; }
  }
  function effacer() {
    try { sessionStorage.removeItem('quiz'); } catch (e) { /* ignoré */ }
  }

  // ---------- accueil ----------

  function montrerErreur(msg) { $('erreur').textContent = msg || ''; }

  function choisirOnglet(creer) {
    $('form-creer').hidden = !creer;
    $('form-rejoindre').hidden = creer;
    $('onglet-creer').classList.toggle('actif', creer);
    $('onglet-rejoindre').classList.toggle('actif', !creer);
    montrerErreur('');
  }

  function pseudoSaisi() {
    const p = $('pseudo').value.trim();
    if (!p) { montrerErreur('Entre un pseudo.'); $('pseudo').focus(); return null; }
    return p;
  }

  async function creer() {
    const pseudo = pseudoSaisi();
    if (!pseudo) return;
    const nb = parseInt($('nb').value, 10);
    if (!nb || nb < 1) { montrerErreur('Entre un nombre de questions valide.'); return; }
    try {
      const r = await api('creer', { pseudo: pseudo, nb: nb });
      entrer({ code: r.code, id: r.id, pseudo: pseudo });
    } catch (e) { montrerErreur(e.api ? e.message : 'Serveur injoignable.'); }
  }

  async function rejoindre() {
    const pseudo = pseudoSaisi();
    if (!pseudo) return;
    const code = $('code').value.trim();
    if (!code) { montrerErreur('Entre le code de la partie.'); $('code').focus(); return; }
    try {
      const r = await api('rejoindre', { code: code, pseudo: pseudo });
      entrer({ code: code, id: r.id, pseudo: pseudo });
    } catch (e) { montrerErreur(e.api ? e.message : 'Serveur injoignable.'); }
  }

  // ---------- partie ----------

  function entrer(s) {
    session = s;
    sauver();
    numAffiche = 0;
    reponses = {};
    echecs = 0;
    montrerErreur('');
    $('ecran-accueil').hidden = true;
    $('ecran-jeu').hidden = false;
    $('code-affiche').textContent = s.code;
    rafraichir();
    arreter();
    minuteur = setInterval(rafraichir, PAS_MS);
  }

  function arreter() {
    if (minuteur) { clearInterval(minuteur); minuteur = null; }
  }

  function quitter(message) {
    arreter();
    session = null;
    effacer();
    $('bandeau').hidden = true;
    $('ecran-jeu').hidden = true;
    $('ecran-accueil').hidden = false;
    montrerErreur(message || '');
  }

  async function rafraichir() {
    if (enCours || !session) return;
    enCours = true;
    try {
      const e = await api('etat', { code: session.code, id: session.id }, 'GET');
      echecs = 0;
      $('bandeau').hidden = true;
      dessiner(e);
    } catch (err) {
      if (err.api) {
        quitter('La partie n\'existe plus (' + err.message + ').');
      } else {
        echecs++;
        if (echecs >= 2) $('bandeau').hidden = false;
      }
    } finally {
      enCours = false;
    }
  }

  function dessiner(e) {
    $('phase-label').textContent = PHASES[e.phase] || e.phase;
    $('zone-attente').hidden = e.phase !== 'ATTENTE';
    $('zone-question').hidden = !(e.phase === 'QUESTION' || e.phase === 'CORRECTION');
    $('zone-fin').hidden = e.phase !== 'TERMINEE';
    $('titre-liste').textContent = e.phase === 'ATTENTE' ? 'Joueurs' : 'Classement';

    dessinerClassement(e.scores, e.phase === 'ATTENTE');

    if (e.phase === 'ATTENTE') {
      const hote = session.id === 0;
      $('btn-demarrer').hidden = !hote;
      $('texte-attente').textContent = hote
        ? 'Donne le code aux autres joueurs, puis démarre quand tout le monde est là.'
        : 'En attente du démarrage par l\'hôte…';
    } else if (e.phase === 'QUESTION' || e.phase === 'CORRECTION') {
      dessinerQuestion(e);
    } else if (e.phase === 'TERMINEE') {
      dessinerFin(e.scores);
      arreter();
    }
  }

  function dessinerClassement(scores, attente) {
    const liste = scores.map((s, i) => ({ pseudo: s.pseudo, score: s.score, ordre: i }));
    if (!attente) {
      liste.sort((a, b) => b.score - a.score || a.ordre - b.ordre);
    }
    const ol = $('classement');
    ol.textContent = '';
    liste.forEach((s, i) => {
      const li = document.createElement('li');
      const gauche = document.createElement('span');
      if (s.pseudo === session.pseudo) gauche.className = 'moi';
      if (!attente) {
        const rang = document.createElement('span');
        rang.className = 'rang';
        rang.textContent = (i + 1) + '.';
        gauche.appendChild(rang);
      }
      gauche.appendChild(document.createTextNode(
        s.pseudo + (s.pseudo === session.pseudo ? ' (toi)' : '')));
      li.appendChild(gauche);
      if (!attente) {
        const pts = document.createElement('span');
        pts.className = 'pts';
        pts.textContent = s.score + ' pts';
        li.appendChild(pts);
      }
      ol.appendChild(li);
    });
  }

  function dessinerQuestion(e) {
    const q = e.question;
    if (q.numero !== numAffiche) {          // nouvelle question : on redessine les boutons
      numAffiche = q.numero;
      $('num').textContent = 'Question ' + q.numero;
      $('texte').textContent = q.texte;
      $('info-reponse').textContent = '';
      $('info-reponse').className = 'info';
      const zone = $('choix');
      zone.textContent = '';
      q.choix.forEach((texte, i) => {
        const b = document.createElement('button');
        b.type = 'button';
        const lettre = document.createElement('span');
        lettre.className = 'lettre';
        lettre.textContent = 'ABCD'.charAt(i);
        b.appendChild(lettre);
        b.appendChild(document.createTextNode(texte));
        b.addEventListener('click', () => repondre(q.numero, i + 1, b));
        zone.appendChild(b);
      });
    }

    const boutons = $('choix').children;
    const deja = reponses[q.numero];

    if (e.phase === 'QUESTION') {
      $('chrono').textContent = e.tempsRestant + ' s';
      $('barre-remplie').style.width = Math.min(100, (e.tempsRestant / DUREE) * 100) + '%';
      if (deja && deja.acceptee) {
        $('info-reponse').textContent = 'Réponse envoyée. En attente des autres joueurs…';
      }
      // Après la fin du temps, ou si la réponse est prise, on verrouille.
      if (e.tempsRestant === 0 || (deja && deja.acceptee)) {
        for (const b of boutons) b.disabled = true;
      }
    } else {                                  // CORRECTION
      $('chrono').textContent = '';
      $('barre-remplie').style.width = '0%';
      const bon = q.choix.indexOf(e.correction);
      for (let i = 0; i < boutons.length; i++) {
        boutons[i].disabled = true;
        boutons[i].classList.remove('choisi');
        if (i === bon) boutons[i].classList.add('juste');
        else if (deja && deja.acceptee && deja.choix === i + 1) boutons[i].classList.add('faux');
      }
      const info = $('info-reponse');
      if (!deja || !deja.acceptee) {
        info.textContent = 'Pas de réponse. Bonne réponse : ' + e.correction;
        info.className = 'info mauvais';
      } else if (deja.choix === bon + 1) {
        info.textContent = 'Bonne réponse !';
        info.className = 'info bon';
      } else {
        info.textContent = 'Mauvaise réponse. Bonne réponse : ' + e.correction;
        info.className = 'info mauvais';
      }
    }
  }

  async function repondre(num, choix, bouton) {
    if (reponses[num]) return;                // une seule réponse par question
    const boutons = $('choix').children;
    for (const b of boutons) b.disabled = true;
    bouton.classList.add('choisi');
    try {
      const r = await api('repondre', { code: session.code, id: session.id, num: num, choix: choix });
      reponses[num] = { choix: choix, acceptee: r.ok };
      if (!r.ok) {
        bouton.classList.remove('choisi');
        $('info-reponse').textContent = 'Réponse refusée (trop tard ou déjà répondu).';
        $('info-reponse').className = 'info mauvais';
      } else {
        $('info-reponse').textContent = 'Réponse envoyée. En attente des autres joueurs…';
        $('info-reponse').className = 'info';
      }
    } catch (e) {
      bouton.classList.remove('choisi');
      for (const b of boutons) b.disabled = false;   // on laisse réessayer
      $('info-reponse').textContent = e.api ? e.message : 'Réseau indisponible, réessaie.';
      $('info-reponse').className = 'info mauvais';
    }
  }

  function dessinerFin(scores) {
    let max = -1;
    scores.forEach((s) => { if (s.score > max) max = s.score; });
    const gagnants = scores.filter((s) => s.score === max).map((s) => s.pseudo);
    $('vainqueur').textContent = (gagnants.length > 1 ? 'Égalité : ' : 'Vainqueur : ')
      + gagnants.join(', ') + ' (' + max + ' pts)';
  }

  async function demarrer() {
    $('btn-demarrer').disabled = true;
    try {
      await api('demarrer', { code: session.code, id: session.id });
      rafraichir();
    } catch (e) {
      $('texte-attente').textContent = e.api ? e.message : 'Serveur injoignable.';
    } finally {
      $('btn-demarrer').disabled = false;
    }
  }

  // ---------- démarrage de la page ----------

  $('onglet-creer').addEventListener('click', () => choisirOnglet(true));
  $('onglet-rejoindre').addEventListener('click', () => choisirOnglet(false));
  $('btn-creer').addEventListener('click', creer);
  $('btn-rejoindre').addEventListener('click', rejoindre);
  $('btn-demarrer').addEventListener('click', demarrer);
  $('btn-rejouer').addEventListener('click', () => quitter(''));
  $('pseudo').addEventListener('keydown', (e) => {
    if (e.key === 'Enter') { $('form-creer').hidden ? rejoindre() : creer(); }
  });
  $('nb').addEventListener('keydown', (e) => { if (e.key === 'Enter') creer(); });
  $('code').addEventListener('keydown', (e) => { if (e.key === 'Enter') rejoindre(); });

  api('info', null, 'GET').then((info) => {
    $('nb-max').textContent = '(1 à ' + info.nbMax + ')';
    $('nb').max = info.nbMax;
    if (parseInt($('nb').value, 10) > info.nbMax) $('nb').value = info.nbMax;
  }).catch(() => { /* l'accueil reste utilisable */ });

  const sauve = lireSauvegarde();
  if (sauve && sauve.code) entrer(sauve);
})();