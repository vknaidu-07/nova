const CONTACT_ENDPOINT='https://formsubmit.co/ajax/kushwanthkrishna18@gmail.com';
const EMAIL_PATTERN=/^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/;

type StatusState='idle'|'sending'|'success'|'activation'|'error';

interface FormSubmitResponse{
  success?:boolean|string;
  message?:string;
}

export function createContactForm(){
  const form=document.querySelector<HTMLFormElement>('#contact-form');
  if(!form)return()=>{};

  const nameInput=form.querySelector<HTMLInputElement>('#contact-name')!;
  const emailInput=form.querySelector<HTMLInputElement>('#contact-email')!;
  const topicInput=form.querySelector<HTMLSelectElement>('#contact-topic')!;
  const messageInput=form.querySelector<HTMLTextAreaElement>('#contact-message')!;
  const honeyInput=form.querySelector<HTMLInputElement>('#contact-honey')!;
  const submitButton=form.querySelector<HTMLButtonElement>('.contact-submit')!;
  const submitLabel=submitButton.querySelector<HTMLSpanElement>('.contact-submit-label')!;
  const statusEl=form.querySelector<HTMLParagraphElement>('#contact-status')!;

  const errors={
    name:form.querySelector<HTMLParagraphElement>('#contact-name-error')!,
    email:form.querySelector<HTMLParagraphElement>('#contact-email-error')!,
    message:form.querySelector<HTMLParagraphElement>('#contact-message-error')!,
  };

  let submitting=false;

  const setStatus=(state:StatusState,text:string)=>{
    statusEl.dataset.state=state;
    statusEl.textContent=text;
  };

  const setFieldError=(input:HTMLInputElement|HTMLTextAreaElement,errorEl:HTMLParagraphElement,message:string)=>{
    if(message){
      input.setAttribute('aria-invalid','true');
      errorEl.textContent=message;
    }else{
      input.removeAttribute('aria-invalid');
      errorEl.textContent='';
    }
  };

  const validateField=(field:'name'|'email'|'message'):string=>{
    if(field==='name'){
      const value=nameInput.value.trim();
      if(!value)return'Please enter your name.';
      if(value.length>120)return'Please keep your name under 120 characters.';
      return'';
    }
    if(field==='email'){
      const value=emailInput.value.trim();
      if(!value)return'Please enter your email address.';
      if(!EMAIL_PATTERN.test(value))return'Please enter a valid email address.';
      return'';
    }
    const value=messageInput.value.trim();
    if(!value)return'Please enter a message.';
    if(value.length<10)return'Please write at least 10 characters so we know how to help.';
    if(value.length>3000)return'Please keep your message under 3000 characters.';
    return'';
  };

  const validateAll=()=>{
    const nameError=validateField('name');
    const emailError=validateField('email');
    const messageError=validateField('message');
    setFieldError(nameInput,errors.name,nameError);
    setFieldError(emailInput,errors.email,emailError);
    setFieldError(messageInput,errors.message,messageError);
    if(nameError){nameInput.focus();return false;}
    if(emailError){emailInput.focus();return false;}
    if(messageError){messageInput.focus();return false;}
    return true;
  };

  const onInput=(input:HTMLInputElement|HTMLTextAreaElement,field:'name'|'email'|'message')=>()=>{
    if(input.getAttribute('aria-invalid')==='true'){
      setFieldError(input,errors[field],validateField(field));
    }
  };

  const nameListener=onInput(nameInput,'name');
  const emailListener=onInput(emailInput,'email');
  const messageListener=onInput(messageInput,'message');

  const setBusy=(busy:boolean)=>{
    submitting=busy;
    submitButton.disabled=busy;
    form.setAttribute('aria-busy',String(busy));
    submitLabel.textContent=busy?'Sending...':'Send message';
  };

  const onSubmit=async(event:SubmitEvent)=>{
    event.preventDefault();
    if(submitting)return;
    setStatus('idle','');

    if(!validateAll()){
      setStatus('error','Please fix the highlighted fields above before sending.');
      return;
    }

    if(honeyInput.value.trim()!==''){
      form.reset();
      setStatus('success','Message sent. Thanks for reaching out.');
      return;
    }

    const name=nameInput.value.trim().replace(/[\r\n]+/g,' ');
    const email=emailInput.value.trim().replace(/[\r\n]+/g,' ');
    const topic=topicInput.value;
    const message=messageInput.value.trim();

    setBusy(true);
    setStatus('sending','Sending your message...');

    try{
      const response=await fetch(CONTACT_ENDPOINT,{
        method:'POST',
        headers:{
          'Content-Type':'application/json',
          Accept:'application/json',
        },
        body:JSON.stringify({
          name,
          email,
          topic,
          message,
          _subject:`NOVA website — ${topic}: ${name}`,
          _template:'table',
          _captcha:'false',
          _honey:'',
        }),
      });

      const data=(await response.json().catch(()=>({}))) as FormSubmitResponse;
      const ok=data.success===true||data.success==='true';

      if(response.ok&&ok){
        form.reset();
        setStatus('success','Message sent! Thanks for reaching out — we’ll reply to your email.');
        return;
      }

      if(typeof data.message==='string'&&/activat/i.test(data.message)){
        setStatus('activation','Almost ready — a one-time activation email was sent to the site owner’s inbox. Your message is saved and will arrive once activated.');
        return;
      }

      setStatus('error','Couldn’t send your message right now. Please try again in a moment.');
    }catch{
      setStatus('error','Couldn’t send your message. Please check your internet connection and try again.');
    }finally{
      setBusy(false);
    }
  };

  nameInput.addEventListener('input',nameListener);
  emailInput.addEventListener('input',emailListener);
  messageInput.addEventListener('input',messageListener);
  form.addEventListener('submit',onSubmit);

  return()=>{
    nameInput.removeEventListener('input',nameListener);
    emailInput.removeEventListener('input',emailListener);
    messageInput.removeEventListener('input',messageListener);
    form.removeEventListener('submit',onSubmit);
  };
}
