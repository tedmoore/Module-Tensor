AutoAgent : MT_Module {

	var <synth, buffer, cb, target;

	*initClass {
		StartUp.defer {
			SynthDef(\cm_auto_agent,{
				arg gate = 1, buf, pauseGate = 1, outBus, inBus, cb;
				var c_buf, in, in_onsets, retrig, local_buf, reset_pos, speed, pan, trig_ff, env, playrate, bufframes;
				var og_phs, local_phs, sig, onset, analysis, rec_env;

				var thresh = 0.5, rate = 1, lock_vals = 1, pause_in_onsets = 1, rec_local_buf = 0, local_buf_mix = 0;

				//0       1     2          3                4              5
				# thresh, rate, lock_vals, pause_in_onsets, rec_local_buf, local_buf_mix = In.kr(cb,6);

				c_buf = LocalBuf.newFrom(1.dup(8));
				in = Mix(In.ar(inBus,ModuleTensor.numChannelsPerBus));
				in_onsets = Gate.kr(Onsets.kr(FFT(LocalBuf(1024),in),thresh,relaxtime:0.1),pause_in_onsets);
				retrig = BufRd.kr(1,c_buf,DC.kr(0),0,1) + in_onsets;
				local_buf = LocalBuf(SampleRate.ir * 8, 1);

				reset_pos = BufRd.kr(1,c_buf,TIRand.kr(0,6,Gate.kr(retrig,1-lock_vals) + in_onsets),0,1);
				speed = BufRd.kr(1,c_buf,TIRand.kr(0,6,Gate.kr(retrig,1-lock_vals) + in_onsets),0,1).linexp(0,1,0.5,2);//.lag(Timer.kr(retrig));
				pan = BufRd.kr(1,c_buf,TIRand.kr(0,6,Gate.kr(retrig,1-lock_vals) + in_onsets),0,1).linlin(0.0,1.0,-2.0,2.0).tanh;

				trig_ff = ToggleFF.kr(retrig);
				env = EnvGen.kr(Env.asr(0.03,1,0.03),[trig_ff,1-trig_ff]);

				playrate = speed * rate * BufRateScale.kr(buf);
				bufframes = BufFrames.kr(buf);

				og_phs = Phasor.ar([trig_ff,1-trig_ff],playrate,0,bufframes,reset_pos*bufframes);
				local_phs = Phasor.ar([trig_ff,1-trig_ff],1,0,BufFrames.kr(local_buf),reset_pos*BufFrames.kr(local_buf));
				sig = SelectX.ar(local_buf_mix,[Mix(BufRd.ar(2,buf,og_phs,1,4) * env),BufRd.ar(1,local_buf,local_phs,1,4) * env]);

				onset = Onsets.kr(FFT(LocalBuf(1024),Mix(sig)),threshold:thresh);
				analysis = FluidSpectralShape.kr(Mix(sig));

				rec_env = EnvGen.kr(Env.asr(0.03,1,0.03),rec_local_buf);
				RecordBuf.ar(in * rec_env,local_buf,run:rec_env > 0.0,loop:1);

				analysis = MinMaxScaler.kr(analysis);

				BufWr.kr(onset,c_buf,DC.kr(0),0);
				analysis.do({
					arg val, i;
					BufWr.kr(Gate.kr(TChoose.kr(retrig,[val,1-val]),1-lock_vals),c_buf,i + 1,0);
				});
				sig = Pan2.ar(Mix(sig),pan.lag(0.1));
				sig = sig * PauseFreeGate(gate,pauseGate);
				Out.ar(outBus,sig);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target_, parent_, action;

		target = target_;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,6);

		synth = Synth(\cm_auto_agent,[\inBus,inBus_,\outBus,outBus_,\cb,cb],target);

		MT_OpenDialogButton(
			parent: this,
			identifier: \openFile,
			state: ["open file"],
			okFunc: {
				arg path;
				buffer = Buffer.read(target.server,path,action:{
					arg b;
					synth.set(\buf,b);
				});
			},
			cancelFunc: nil,
			multipleSelection: false,
			defaultPath: nil
		);

		this.addSlider(
			label:\thresh,
			controlSpec: ControlSpec(0.05,1.5),
			action: nil,
			initVal: 0.5,
			synthParamTarget:SynthParamTarget(cb.subBus(0),synth)
		);

		this.addSlider(
			label: \rate,
			controlSpec: ControlSpec(0.1,4,\exp),
			action: nil,
			initVal: 1,
			synthParamTarget:SynthParamTarget(cb.subBus(1),synth)
		);

		// vals gate
		MT_Toggle(
			parent: this,
			identifier: \valsGate,
			states: [["vals not locked",Color.black,Color.green],["vals locked",Color.black,Color.red]],
			action:nil,
			synthParamTarget: SynthParamTarget(cb.subBus(2),synth)
		);

		// use in onsets
		MT_Toggle(
			parent: this,
			identifier: \useInputOnsets,
			states: [["in onsets ON",Color.black,Color.green],["in onsets OFF",Color.black,Color.red]],
			action: nil,
			synthParamTarget: SynthParamTarget(cb.subBus(3),synth)
		);

		// rec local buf
		MT_Toggle(
			parent: this,
			identifier: \rec,
			states: [["not recording",Color.black,Color.gray],["recording",Color.black,Color.red]],
			action: nil,
			synthParamTarget: SynthParamTarget(cb.subBus(4),synth)
		);

		// local buf mix
		this.addSlider(
			label:\localBufMix,
			controlSpec: ControlSpec(0.0,1.0),
			action: nil,
			initVal: 0,
			synthParamTarget:SynthParamTarget(cb.subBus(5),synth)
		);

		this.finishGUI;

		action.(this);
	}

	free {
		this.removeAssignmentsFromHIDManager;
		synth.set(\gate,0);
		cb.free;
		win.close;
	}

	run {
		arg bool;
		if(bool){ synth.run(true) };
		synth.set(\pauseGate,bool.asInteger);
	}
}
