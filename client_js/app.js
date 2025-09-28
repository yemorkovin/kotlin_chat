class WebSocketClient{
    constructor(){
        this.socket = null;
        this.isConnected = false;
        this.clientId = null;
        this.initElements();
        this.bindEvents();
    }

    initElements(){
        this.serverUrl = document.getElementById('serverUrl');
        this.connectBtn = document.getElementById('connectBtn');
        this.disconnectBtn = document.getElementById('disconnectBtn');
        this.status = document.getElementById('status');
        this.messages = document.getElementById('messages');
        this.messageInput = document.getElementById('messageInput');
        this.sendBtn = document.getElementById('sendBtn');

    }

    bindEvents(){
        this.connectBtn.addEventListener('click', () => this.connect());
        this.disconnectBtn.addEventListener('click', () => this.disconnect());
        this.sendBtn.addEventListener('click', () => this.sendMessage());
        this.messageInput.addEventListener('keypress', (e) => {
            if(e.key == 'Enter'){
                this.sendMessage();
            }
        });
    }
    connect(){
        const url = this.serverUrl.value.trim();
        if(!url){
            alert('Введите URL сервера');
            return;
        }
        try{
            this.socket = new WebSocket(url);
            this.socket.onopen = (event) => {
                this.isConnected = true;
                this.addSystemMessage('Подключение установлено');
                this.update();
            }

            this.socket.onmessage = (event) => {
                this.handleMessage(event.data);
            }

            this.socket.onclose = (event) => {
                this.isConnected = false;
                this.addSystemMessage('Соединение закрыто');
                this.update();   
            }

            this.socket.onerror = (event) => {
                this.addSystemMessage('Ошибка соединения');
            }

        }catch(error){
            console.error('Connection error');
            this.addSystemMessage('Ошибка соединения');
        }
    }

    handleMessage(data){
        const message = data.toString();
        if(message.includes('Добро пожаловать')){
            const idM = message.match(/id: (\d+)/);
            if(idM){
                this.clientId = idM;
            }
            this.addSystemMessage(message);
        }else{
            this.addMessage(message, 'other');
        }
    }

    addMessage(text, type){
        const messageDiv = document.createElement('div');
        messageDiv.className = `message ${type}`;
        messageDiv.textContent = text;
        this.messages.appendChild(messageDiv);
        this.messages.scrollTop = this.messages.scrollHeight;
    }
    addSystemMessage(message){
        const messageDiv = document.createElement('div');
        messageDiv.className = 'message system';
        messageDiv.textContent = message;
        this.messages.appendChild(messageDiv);
        this.messages.scrollTop = this.messages.scrollHeight;
    }
    disconnect(){
        if(this.socket){
            this.socket.close();
            this.socket = null;
        }
        this.addSystemMessage('Отключено');
        this.isConnected = false;
        this.update();
        
    }

    sendMessage(){
        if(!this.isConnected || !this.socket){
            this.addSystemMessage('Нет подключения к серверу!');
            return;
        }
        const message = this.messageInput.value.trim();
        if(!message) return;

        try{
            this.socket.send(message);
            this.addMessage(message, 'own');
            this.messageInput.value = '';
        }catch(error){
            this.addSystemMessage('Ошибка отправки сообщения!');
        }
    }

    update(){
        if(this.isConnected){
            this.status.textContent = 'Подключено' + (this.clientId ? `(ID: ${this.clientId})`:'');
            this.status.className = 'status connected';
            this.connectBtn.disabled = true;

            this.disconnectBtn.disabled = false;
            this.messageInput.disabled = false;
            this.sendBtn.disabled = false;
            this.serverUrl.disabled = true;
        }else{
            this.status.textContent = 'Не подключено';
            this.status.className = 'status disconnected';
            this.connectBtn.disabled = false;

            this.disconnectBtn.disabled = true;
            this.messageInput.disabled = true;
            this.sendBtn.disabled = true;
            this.serverUrl.disabled = false;
            this.clientId = null;
            
        }
    }
}



let w = new WebSocketClient();