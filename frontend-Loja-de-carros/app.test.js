const fs = require('fs');
const path = require('path');

const html = fs.readFileSync(path.resolve(__dirname, 'index.html'), 'utf8');
const js = fs.readFileSync(path.resolve(__dirname, 'app.js'), 'utf8');

const carrosMock = [
    {
        id: 1,
        marca: 'Toyota',
        modelo: 'Corolla',
        anoFabricacao: 2023,
        anoModelo: 2024,
        cor: 'Prata',
        quilometragem: 12000,
        tipoCombustivel: 'FLEX',
        tipoTransmissao: 'AUTOMATICO',
        preco: 135000,
        descricao: 'Completo',
        situacao: 'DISPONIVEL',
        fotografiaPrincipal: 'corolla.jpg'
    },
    {
        id: 2,
        marca: 'Chevrolet',
        modelo: 'Onix',
        anoFabricacao: 2022,
        anoModelo: 2023,
        cor: 'Branco',
        quilometragem: 15000,
        tipoCombustivel: 'FLEX',
        tipoTransmissao: 'MANUAL',
        preco: 75000,
        descricao: 'Econômico',
        situacao: 'VENDIDO',
        fotografiaPrincipal: 'onix.jpg'
    }
];

beforeAll(() => {
    document.documentElement.innerHTML = html;

    global.alert = jest.fn();
    global.confirm = jest.fn(() => true);
    global.fetch = jest.fn(() =>
        Promise.resolve({
            ok: true,
            status: 200,
            json: () => Promise.resolve(carrosMock),
            text: () => Promise.resolve('')
        })
    );

    window.eval(js);
});

beforeEach(() => {
    jest.clearAllMocks();
});

test('renderizar a listagem de veículos disponíveis no catálogo', () => {
    window.renderizarCatalogo(carrosMock);

    const catalogo = document.getElementById('listaCatalogo').innerHTML;
    expect(catalogo).toContain('Toyota Corolla');
    expect(catalogo).toContain('R$ 135000');
    expect(catalogo).not.toContain('Chevrolet Onix');
});

test('validar os campos obrigatórios do formulário de login', () => {
    const email = document.getElementById('loginEmail');
    const senha = document.getElementById('loginSenha');

    email.value = '';
    senha.value = '';
    expect(document.getElementById('formLogin').checkValidity()).toBe(false);

    email.value = 'email-invalido';
    senha.value = '1234';
    expect(document.getElementById('formLogin').checkValidity()).toBe(false);

    email.value = 'cliente@teste.com';
    senha.value = '1234';
    expect(document.getElementById('formLogin').checkValidity()).toBe(true);
});

test('evalidar os campos obrigatórios do formulário de cadastro de veículos', () => {
    const form = document.getElementById('formCadastroCarro');
    form.reset();
    expect(form.checkValidity()).toBe(false);

    document.getElementById('cMarca').value = 'Fiat';
    document.getElementById('cModelo').value = 'Pulse';
    document.getElementById('cAnoFab').value = '2024';
    document.getElementById('cAnoMod').value = '2024';
    document.getElementById('cCor').value = 'Vermelho';
    document.getElementById('cKm').value = '0';
    document.getElementById('cPreco').value = '110000';
    document.getElementById('cDesc').value = 'Zero km';

    expect(form.checkValidity()).toBe(true);
});

test('consultar a API de veículos e atualizar a listagem', async () => {
    global.fetch.mockResolvedValueOnce({
        ok: true,
        status: 200,
        json: () => Promise.resolve(carrosMock)
    });

    await window.carregarCatalogo();

    expect(global.fetch).toHaveBeenCalledWith(
        'http://localhost:8081/carro',
        expect.any(Object)
    );
    expect(document.getElementById('listaCatalogo').innerHTML).toContain('Toyota Corolla');
});

test('abrir o modal de agendamento e carregar horários disponíveis', async () => {
    global.fetch.mockResolvedValueOnce({
        ok: true,
        status: 200,
        json: () => Promise.resolve(['09:00', '10:30', '14:00'])
    });

    window.abrirModalAgendamento(1);
    await new Promise(resolve => setTimeout(resolve, 0));

    const modal = document.getElementById('modalAgendamento');
    const horarios = document.getElementById('listaHorarios').innerHTML;

    expect(modal.classList.contains('escondido')).toBe(false);
    expect(horarios).toContain('09:00');
    expect(horarios).toContain('14:00');
});