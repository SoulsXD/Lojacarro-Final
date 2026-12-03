const HOST = window.location.hostname || 'localhost';
const API_BASE_CARROS = `http://${HOST}:8081`;
const API_BASE_USUARIOS = `http://${HOST}:8082`;

const API_USUARIOS = `${API_BASE_USUARIOS}/usuarios`;
const API_LOGS = `${API_BASE_USUARIOS}/logs`;
const API_CARROS = `${API_BASE_CARROS}/carro`;
const API_AGENDAMENTOS = `${API_BASE_CARROS}/agendamento`;
const STORAGE_KEY = 'lojacarro_sessao';

let sessaoAtual = JSON.parse(localStorage.getItem(STORAGE_KEY) || 'null');
let carrosGlobal = [];
let carroAgendamentoId = null;
let horarioSelecionado = null;

function getHeaders(incluirJson = true) {
    const h = incluirJson ? { 'Content-Type': 'application/json' } : {};
    if (sessaoAtual) {
        h['Authorization'] = 'Bearer ' + sessaoAtual.token;
        h['idUsuario'] = String(sessaoAtual.id);
        h['Id-Usuario-Logado'] = String(sessaoAtual.id);
        h['Cargo-Usuario-Logado'] = sessaoAtual.cargo;
    }
    return h;
}

async function api(url, opcoes = {}) {
    document.getElementById('loading').classList.remove('escondido');
    try {
        if (sessaoAtual && !url.includes('/login')) {
            const check = await fetch(`${API_USUARIOS}/${sessaoAtual.id}`, { headers: getHeaders() });
            if (check.status === 401 || check.status === 403 || check.status === 404) {
                alert('Sua conta foi removida ou a sessão expirou.');
                sair();
                return check;
            }
        }

        const res = await fetch(url, opcoes);
        if (res.status === 401 && sessaoAtual) {
            alert('Sessão expirada. Faça login novamente.');
            sair();
        }
        return res;
    } finally {
        document.getElementById('loading').classList.add('escondido');
    }
}

async function mostrarSecao(secao) {
    ['telaLogin', 'telaCadastroCliente', 'telaCatalogo', 'telaDetalhes', 'telaMeusAgendamentos', 'telaPainel']
        .forEach(id => document.getElementById(id).classList.add('escondido'));

    if (secao === 'painel' && (!sessaoAtual || sessaoAtual.cargo === 'CLIENTE')) {
        alert('Acesso restrito.');
        return mostrarSecao('catalogo');
    }
    if (secao === 'meusAgendamentos' && !sessaoAtual) {
        alert('Faça login para ver seus agendamentos.');
        return mostrarSecao('login');
    }

    const mapa = {
        login: 'telaLogin',
        cadastroCliente: 'telaCadastroCliente',
        catalogo: 'telaCatalogo',
        detalhes: 'telaDetalhes',
        meusAgendamentos: 'telaMeusAgendamentos',
        painel: 'telaPainel'
    };
    document.getElementById(mapa[secao]).classList.remove('escondido');

    if (secao === 'catalogo') carregarCatalogo();
    if (secao === 'meusAgendamentos') carregarMeusAgendamentos();
    if (secao === 'painel') {
        if (!carrosGlobal.length) await carregarCatalogo();
        preencherSelectCarrosFiltro();
        carregarAgendamentosAdmin();
    }
}

function atualizarMenu() {
    const logado = Boolean(sessaoAtual);
    const isCliente = logado && sessaoAtual.cargo === 'CLIENTE';
    const isStaff = logado && sessaoAtual.cargo !== 'CLIENTE';
    const isAdmin = logado && sessaoAtual.cargo === 'ADMINISTRADOR';

    document.getElementById('btnMenuLogin').classList.toggle('escondido', logado);
    document.getElementById('btnMenuCadastro').classList.toggle('escondido', logado);
    document.getElementById('btnMenuMeusAgendamentos').classList.toggle('escondido', !isCliente);
    document.getElementById('btnMenuPainel').classList.toggle('escondido', !isStaff);
    document.getElementById('secaoPainelAdm').classList.toggle('escondido', !isAdmin);
    document.getElementById('secaoUsuarios').classList.toggle('escondido', !isAdmin);
    document.getElementById('infoUsuario').innerHTML = logado
        ? `${sessaoAtual.nome || sessaoAtual.email} <button class="btn-delete" onclick="sair()">Sair</button>`
        : '';
}

document.getElementById('formLogin').addEventListener('submit', async e => {
    e.preventDefault();
    try {
        const res = await api(`${API_USUARIOS}/login`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                email: document.getElementById('loginEmail').value,
                senha: document.getElementById('loginSenha').value
            })
        });
        if (!res.ok) return alert('E-mail ou senha incorretos.');
        const { token } = await res.json();
        const payload = JSON.parse(atob(token.split('.')[1]));
        sessaoAtual = {
            token,
            cargo: payload.cargo,
            email: payload.sub,
            nome: payload.nome || payload.sub,
            id: payload.id
        };
        localStorage.setItem(STORAGE_KEY, JSON.stringify(sessaoAtual));
        atualizarMenu();
        e.target.reset();
        mostrarSecao(sessaoAtual.cargo === 'CLIENTE' ? 'catalogo' : 'painel');
    } catch {
        alert('Falha ao conectar com a API de Usuários (8082).');
    }
});

function sair() {
    sessaoAtual = null;
    localStorage.removeItem(STORAGE_KEY);
    cancelarEdicao();
    atualizarMenu();
    mostrarSecao('login');
}

document.getElementById('formCadCliente').addEventListener('submit', async e => {
    e.preventDefault();
    try {
        const res = await api(API_USUARIOS, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                nome: document.getElementById('cliNome').value,
                email: document.getElementById('cliEmail').value,
                senha: document.getElementById('cliSenha').value,
                cargo: 'CLIENTE'
            })
        });
        if (!res.ok) return alert('Erro ao criar conta:\n' + await res.text());
        alert('Conta criada com sucesso! Faça login.');
        e.target.reset();
        mostrarSecao('login');
    } catch {
        alert('Falha de conexão com a API.');
    }
});

document.getElementById('formCadastro').addEventListener('submit', async e => {
    e.preventDefault();
    try {
        const res = await api(API_USUARIOS, {
            method: 'POST',
            headers: getHeaders(),
            body: JSON.stringify({
                nome: document.getElementById('nome').value,
                email: document.getElementById('email').value,
                senha: document.getElementById('senha').value,
                cargo: document.getElementById('cargoNovo').value
            })
        });
        if (!res.ok) return alert('Ação negada:\n' + await res.text());
        alert('Usuário registrado!');
        e.target.reset();
        carregarUsuarios();
    } catch {
        alert('Falha de conexão com a API de Usuários.');
    }
});

async function carregarUsuarios() {
    if (!sessaoAtual || sessaoAtual.cargo !== 'ADMINISTRADOR') return;
    try {
        const res = await api(API_USUARIOS, { headers: getHeaders() });
        if (!res.ok) return alert('Erro ao carregar usuários.');
        const usuarios = await res.json();
        document.getElementById('listaUsuarios').innerHTML = usuarios.map(u => `
            <li>
                <span>${u.nome} (${u.email}) - ${u.cargo}</span>
                <button class="btn-delete" onclick="deletarUsuario(${u.id})">Excluir</button>
            </li>`).join('');
    } catch {
        alert('Falha de conexão com a API de Usuários.');
    }
}

async function deletarUsuario(id) {
    if (!confirm('Excluir este usuário?')) return;
    try {
        const res = await api(`${API_USUARIOS}/${id}`, { method: 'DELETE', headers: getHeaders() });
        if (!res.ok) return alert('Erro ao excluir usuário.');
        alert('Usuário excluído.');
        carregarUsuarios();
    } catch {
        alert('Falha de conexão com a API de Usuários.');
    }
}

async function carregarLogs() {
    try {
        const res = await api(API_LOGS, { headers: getHeaders() });
        if (!res.ok) return alert('Erro ao consultar logs.');
        const logs = await res.json();
        document.getElementById('listaLogs').innerHTML = logs.length
            ? logs.map(l => `<li>${l.nome} | Data: ${l.timestampData}</li>`).join('')
            : '<li>Nenhum log encontrado.</li>';
    } catch {
        alert('Falha de conexão com a API de Logs.');
    }
}

function editarCarro(id) {
    const c = carrosGlobal.find(x => x.id === id);
    if (!c) return;
    document.getElementById('cId').value = c.id;
    document.getElementById('cFotoAtual').value = c.fotografiaPrincipal || '';
    document.getElementById('cMarca').value = c.marca;
    document.getElementById('cModelo').value = c.modelo;
    document.getElementById('cAnoFab').value = c.anoFabricacao;
    document.getElementById('cAnoMod').value = c.anoModelo;
    document.getElementById('cCor').value = c.cor;
    document.getElementById('cKm').value = c.quilometragem;
    document.getElementById('cComb').value = c.tipoCombustivel;
    document.getElementById('cTrans').value = c.tipoTransmissao;
    document.getElementById('cPreco').value = c.preco;
    document.getElementById('cSit').value = c.situacao;
    document.getElementById('cDesc').value = c.descricao;
    document.getElementById('cFoto').value = '';
    document.getElementById('tituloFormCarro').innerText = 'Editar Carro';
    document.getElementById('btnSalvarCarro').innerText = 'Atualizar Carro';
    document.getElementById('btnCancelarEdicao').classList.remove('escondido');
    mostrarSecao('painel');
}

function cancelarEdicao() {
    document.getElementById('formCadastroCarro').reset();
    document.getElementById('cId').value = '';
    document.getElementById('cFotoAtual').value = '';
    document.getElementById('tituloFormCarro').innerText = 'Gerenciamento de Carros';
    document.getElementById('btnSalvarCarro').innerText = 'Salvar Carro';
    document.getElementById('btnCancelarEdicao').classList.add('escondido');
}

document.getElementById('formCadastroCarro').addEventListener('submit', async e => {
    e.preventDefault();
    const idEdicao = document.getElementById('cId').value;
    const arquivo = document.getElementById('cFoto').files[0];

    if (!idEdicao && !arquivo) return alert('Selecione uma fotografia.');
    if (arquivo) {
        if (!['image/jpeg', 'image/png', 'image/webp'].includes(arquivo.type))
            return alert('Use apenas JPG, JPEG, PNG ou WebP.');
        if (arquivo.size > 5 * 1024 * 1024)
            return alert('A imagem deve ter no máximo 5 MB.');
    }

    const carro = {
        marca: document.getElementById('cMarca').value,
        modelo: document.getElementById('cModelo').value,
        anoFabricacao: parseInt(document.getElementById('cAnoFab').value),
        anoModelo: parseInt(document.getElementById('cAnoMod').value),
        cor: document.getElementById('cCor').value,
        quilometragem: parseInt(document.getElementById('cKm').value),
        tipoCombustivel: document.getElementById('cComb').value,
        tipoTransmissao: document.getElementById('cTrans').value,
        preco: parseFloat(document.getElementById('cPreco').value),
        descricao: document.getElementById('cDesc').value,
        situacao: document.getElementById('cSit').value,
        fotografiaPrincipal: idEdicao ? (document.getElementById('cFotoAtual').value || 'pendente.jpg') : 'pendente.jpg'
    };

    const url = idEdicao ? `${API_CARROS}/${idEdicao}` : `${API_CARROS}/salvar`;
    const metodo = idEdicao ? 'PUT' : 'POST';

    try {
        const res = await api(url, {
            method: metodo,
            headers: getHeaders(),
            body: JSON.stringify(carro)
        });
        if (!res.ok) return alert('Erro ao salvar carro:\n' + await res.text());
        const salvo = await res.json();

        if (arquivo) {
            const fd = new FormData();
            fd.append('file', arquivo);
            const resFoto = await api(`${API_CARROS}/${salvo.id}/fotografia`, {
                method: 'POST',
                headers: getHeaders(false),
                body: fd
            });
            if (!resFoto.ok) return alert('Carro salvo, mas erro na foto:\n' + await resFoto.text());
        }

        alert(idEdicao ? 'Veículo atualizado!' : 'Veículo cadastrado!');
        cancelarEdicao();
        mostrarSecao('catalogo');
    } catch {
        alert('Falha ao conectar com a API LojaCarro (8081).');
    }
});

async function carregarCatalogo() {
    try {
        const res = await api(API_CARROS, { headers: getHeaders() });
        if (!res.ok) return alert('Erro ao carregar catálogo.');
        carrosGlobal = await res.json();
        aplicarFiltros();
    } catch {
        alert('Falha ao conectar com a API LojaCarro (8081).');
    }
}

function aplicarFiltros() {
    const busca = document.getElementById('filtroBusca').value.trim().toLowerCase();
    const ano = document.getElementById('filtroAno').value.trim();
    const min = parseFloat(document.getElementById('filtroMin').value);
    const max = parseFloat(document.getElementById('filtroMax').value);

    const filtrados = carrosGlobal.filter(c => {
        if (busca && !`${c.marca} ${c.modelo}`.toLowerCase().includes(busca)) return false;
        if (ano && String(c.anoFabricacao) !== ano && String(c.anoModelo) !== ano) return false;
        if (!isNaN(min) && c.preco < min) return false;
        if (!isNaN(max) && c.preco > max) return false;
        return true;
    });
    renderizarCatalogo(filtrados);
}

function limparFiltros() {
    ['filtroBusca', 'filtroAno', 'filtroMin', 'filtroMax'].forEach(id => document.getElementById(id).value = '');
    aplicarFiltros();
}

function renderizarCatalogo(lista) {
    const isStaff = sessaoAtual && sessaoAtual.cargo !== 'CLIENTE';
    document.getElementById('secaoIndisponiveis').classList.toggle('escondido', !isStaff);

    const disp = [];
    const indisp = [];

    lista.forEach(c => {
        const foto = `${API_BASE_CARROS}/imagens/${c.fotografiaPrincipal}`;
        const card = `
            <div class="card-carro" ${c.situacao !== 'DISPONIVEL' ? 'style="opacity:0.65"' : ''}>
                <img src="${foto}" onerror="this.src='https://via.placeholder.com/250x170?text=Sem+Foto'">
                <h3>${c.marca} ${c.modelo}</h3>
                <p>${c.anoFabricacao}/${c.anoModelo} | ${c.quilometragem} km | ${c.cor}</p>
                <h4 style="color:${c.situacao === 'DISPONIVEL' ? 'green' : 'gray'}">R$ ${c.preco}</h4>
                <p><strong>${c.situacao}</strong></p>
                <div class="acoes">
                    <button onclick="verDetalhes(${c.id})">Detalhes</button>
                    ${isStaff ? `<button class="btn-warn" onclick="editarCarro(${c.id})">Editar</button>` : ''}
                </div>
            </div>`;
        if (c.situacao === 'DISPONIVEL') disp.push(card);
        else if (isStaff) indisp.push(card);
    });

    document.getElementById('listaCatalogo').innerHTML = disp.join('') || '<p>Nenhum veículo encontrado.</p>';
    document.getElementById('listaCatalogoIndisponiveis').innerHTML = indisp.join('') || '<p>Nenhum veículo indisponível.</p>';
}

function verDetalhes(id) {
    const c = carrosGlobal.find(x => x.id === id);
    if (!c) return;
    const isStaff = sessaoAtual && sessaoAtual.cargo !== 'CLIENTE';

    let acoes = '<p style="color:red">Faça login para agendar um Test Drive.</p>';
    if (sessaoAtual && sessaoAtual.cargo === 'CLIENTE') {
        acoes = c.situacao === 'DISPONIVEL'
            ? `<button style="margin-top:15px" onclick="abrirModalAgendamento(${c.id})">Agendar Test Drive</button>`
            : '<p style="color:gray">Veículo indisponível para test drive.</p>';
    } else if (isStaff) {
        acoes = `<div class="acoes" style="margin-top:15px">
            <button class="btn-warn" onclick="editarCarro(${c.id})">Editar</button>
            ${c.situacao === 'DISPONIVEL' ? `<button class="btn-delete" onclick="deletarCarro(${c.id})">Inativar</button>` : ''}
        </div>`;
    }

    document.getElementById('detTitulo').innerText = `${c.marca} ${c.modelo}`;
    document.getElementById('detConteudo').innerHTML = `
        <div style="text-align:center;margin-bottom:15px">
           <img src="${API_BASE_CARROS}/imagens/${c.fotografiaPrincipal}" style="max-width:100%;max-height:300px;border-radius:5px" onerror="this.src='https://via.placeholder.com/400x300?text=Sem+Foto'">
        </div>
        <p><strong>Ano:</strong> ${c.anoFabricacao}/${c.anoModelo}</p>
        <p><strong>Cor:</strong> ${c.cor}</p>
        <p><strong>Quilometragem:</strong> ${c.quilometragem} km</p>
        <p><strong>Combustível:</strong> ${c.tipoCombustivel}</p>
        <p><strong>Transmissão:</strong> ${c.tipoTransmissao}</p>
        <p><strong>Situação:</strong> ${c.situacao}</p>
        <p><strong>Preço:</strong> R$ ${c.preco}</p>
        <p><strong>Descrição:</strong> ${c.descricao}</p>
        ${acoes}`;
    mostrarSecao('detalhes');
}

async function deletarCarro(id) {
    if (!confirm('Inativar este veículo?')) return;
    try {
        const res = await api(`${API_CARROS}/${id}`, { method: 'DELETE', headers: getHeaders() });
        if (!res.ok) return alert('Erro ao inativar:\n' + await res.text());
        alert('Veículo inativado.');
        mostrarSecao('catalogo');
    } catch {
        alert('Falha de conexão com a API LojaCarro (8081).');
    }
}

function hojeISO() {
    const d = new Date();
    return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().split('T')[0];
}

function abrirModalAgendamento(carroId) {
    const c = carrosGlobal.find(x => x.id === carroId);
    if (!c) return;
    carroAgendamentoId = carroId;
    horarioSelecionado = null;
    document.getElementById('modalTitulo').innerText = `Agendar Test Drive - ${c.marca} ${c.modelo}`;
    const inputData = document.getElementById('agData');
    inputData.min = hojeISO();
    inputData.value = hojeISO();
    document.getElementById('modalAgendamento').classList.remove('escondido');
    carregarHorariosDisponiveis();
}

function fecharModalAgendamento() {
    document.getElementById('modalAgendamento').classList.add('escondido');
    carroAgendamentoId = null;
    horarioSelecionado = null;
}

async function carregarHorariosDisponiveis() {
    const data = document.getElementById('agData').value;
    const grid = document.getElementById('listaHorarios');
    horarioSelecionado = null;
    if (!data || !carroAgendamentoId) return;

    try {
        const res = await api(`${API_AGENDAMENTOS}/disponiveis?carroId=${carroAgendamentoId}&data=${data}`, {
            headers: getHeaders()
        });
        if (!res.ok) {
            grid.innerHTML = `<p style="grid-column:1/-1;color:red">${await res.text()}</p>`;
            return;
        }
        const horarios = await res.json();
        grid.innerHTML = horarios.length
            ? horarios.map(h => `<button type="button" class="btn-horario" onclick="selecionarHorario(this, '${h}')">${h}</button>`).join('')
            : '<p style="grid-column:1/-1">Nenhum horário disponível nesta data.</p>';
    } catch {
        grid.innerHTML = '<p style="grid-column:1/-1;color:red">Erro ao carregar horários.</p>';
    }
}

function selecionarHorario(btn, horario) {
    document.querySelectorAll('.btn-horario').forEach(b => b.classList.remove('selecionado'));
    btn.classList.add('selecionado');
    horarioSelecionado = horario;
}

async function confirmarAgendamento() {
    const data = document.getElementById('agData').value;
    if (!data || !horarioSelecionado) return alert('Selecione uma data e um horário.');

    try {
        const res = await api(API_AGENDAMENTOS, {
            method: 'POST',
            headers: getHeaders(),
            body: JSON.stringify({
                carroId: carroAgendamentoId,
                nomeCliente: sessaoAtual.nome || sessaoAtual.email,
                data: data,
                horarioInicio: horarioSelecionado
            })
        });
        if (!res.ok) {
            alert('Não foi possível agendar:\n' + await res.text());
            return carregarHorariosDisponiveis();
        }
        alert('Test drive agendado com sucesso!');
        fecharModalAgendamento();
        mostrarSecao('meusAgendamentos');
    } catch {
        alert('Falha de conexão com a API LojaCarro (8081).');
    }
}

async function carregarMeusAgendamentos() {
    try {
        const res = await api(`${API_AGENDAMENTOS}/meus`, { headers: getHeaders() });
        if (!res.ok) return alert('Erro ao carregar agendamentos.');
        const lista = await res.json();
        document.getElementById('listaMeusAgendamentos').innerHTML = lista.length
            ? lista.map(a => `
                <li>
                    <span>
                        <strong>${a.carro.marca} ${a.carro.modelo}</strong> |
                        ${a.data} das ${a.horarioInicio.slice(0,5)} às ${a.horarioFim.slice(0,5)} |
                        <strong>${a.situacao}</strong>
                    </span>
                    ${a.situacao === 'CONFIRMADO'
                ? `<button class="btn-delete" onclick="cancelarAgendamento(${a.id}, false)">Cancelar</button>`
                : ''}
                </li>`).join('')
            : '<li>Você ainda não possui agendamentos.</li>';
    } catch {
        alert('Falha de conexão com a API LojaCarro (8081).');
    }
}

function preencherSelectCarrosFiltro() {
    const sel = document.getElementById('filtroAgCarro');
    const atual = sel.value;
    sel.innerHTML = '<option value="">Todos os veículos</option>' +
        carrosGlobal.map(c => `<option value="${c.id}">${c.marca} ${c.modelo} (${c.anoFabricacao})</option>`).join('');
    sel.value = atual;
}

function limparFiltrosAgendamento() {
    document.getElementById('filtroAgData').value = '';
    document.getElementById('filtroAgCarro').value = '';
    carregarAgendamentosAdmin();
}

async function carregarAgendamentosAdmin() {
    const data = document.getElementById('filtroAgData').value;
    const carroId = document.getElementById('filtroAgCarro').value;
    const params = new URLSearchParams();
    if (data) params.append('data', data);
    if (carroId) params.append('carroId', carroId);
    const query = params.toString() ? `?${params.toString()}` : '';

    try {
        const res = await api(`${API_AGENDAMENTOS}${query}`, { headers: getHeaders() });
        if (!res.ok) return alert('Erro ao carregar agendamentos.');
        const lista = await res.json();
        document.getElementById('listaAgendamentosAdmin').innerHTML = lista.length
            ? lista.map(a => `
                <li>
                    <span>
                        <strong>${a.nomeCliente}</strong> |
                        ${a.carro.marca} ${a.carro.modelo} |
                        ${a.data} (${a.horarioInicio.slice(0,5)} - ${a.horarioFim.slice(0,5)}) |
                        <strong>${a.situacao}</strong>
                    </span>
                    ${a.situacao === 'CONFIRMADO' ? `
                        <div>
                            <button class="btn-sec" onclick="marcarRealizado(${a.id})">Realizado</button>
                            <button class="btn-delete" onclick="cancelarAgendamento(${a.id}, true)">Cancelar</button>
                        </div>` : ''}
                </li>`).join('')
            : '<li>Nenhum agendamento encontrado.</li>';
    } catch {
        alert('Falha de conexão com a API LojaCarro (8081).');
    }
}

async function cancelarAgendamento(id, isAdmin) {
    if (!confirm('Deseja cancelar este agendamento?')) return;
    try {
        const res = await api(`${API_AGENDAMENTOS}/${id}/cancelar`, { method: 'PUT', headers: getHeaders() });
        if (!res.ok) return alert('Erro ao cancelar:\n' + await res.text());
        alert('Agendamento cancelado.');
        isAdmin ? carregarAgendamentosAdmin() : carregarMeusAgendamentos();
    } catch {
        alert('Falha de conexão com a API LojaCarro (8081).');
    }
}

async function marcarRealizado(id) {
    if (!confirm('Marcar este test drive como realizado?')) return;
    try {
        const res = await api(`${API_AGENDAMENTOS}/${id}/realizar`, { method: 'PUT', headers: getHeaders() });
        if (!res.ok) return alert('Erro ao atualizar:\n' + await res.text());
        alert('Agendamento marcado como REALIZADO.');
        carregarAgendamentosAdmin();
    } catch {
        alert('Falha de conexão com a API LojaCarro (8081).');
    }
}

atualizarMenu();
mostrarSecao('catalogo');